package com.flownex.shared.audit;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.flownex.shared.api.ErrorCoded;
import com.flownex.shared.api.TraceIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Aspect
@Component
public class AuditAspect {

    private static final Logger LOG = LoggerFactory.getLogger(AuditAspect.class);
    private static final int MAX_PARAM_TEXT = 200;
    private static final Pattern SENSITIVE_FIELD = Pattern.compile(
            "(?i)(password|passwd|token|phone|mobile|address|recipient|secret|authorization)"
    );

    private final OperationLogService operationLogService;
    private final ObjectMapper objectMapper;
    private final ExpressionParser expressionParser = new SpelExpressionParser();

    public AuditAspect(OperationLogService operationLogService, ObjectMapper objectMapper) {
        this.operationLogService = operationLogService;
        this.objectMapper = objectMapper;
    }

    @Around("@annotation(audited)")
    public Object around(ProceedingJoinPoint joinPoint, Audited audited) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Object[] arguments = joinPoint.getArgs();

        Object result;
        try {
            result = joinPoint.proceed();
        } catch (Throwable error) {
            writeLog(
                    audited,
                    signature,
                    arguments,
                    null,
                    error,
                    resolveActor(audited, signature, arguments)
            );
            throw error;
        }

        writeLog(
                audited,
                signature,
                arguments,
                result,
                null,
                resolveActor(audited, signature, arguments)
        );
        return result;
    }

    private void writeLog(
            Audited audited,
            MethodSignature signature,
            Object[] arguments,
            Object result,
            Throwable error,
            Actor actor
    ) {
        try {
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("handler", signature.getDeclaringType().getSimpleName()
                    + "#" + signature.getName());
            detail.put("params", parameterSnapshot(signature, arguments));
            if (error != null) {
                detail.put("errorType", error.getClass().getSimpleName());
                if (error instanceof ErrorCoded coded) {
                    detail.put("errorCode", coded.code());
                }
                detail.put("errorMessage", truncate(error.getMessage(), MAX_PARAM_TEXT));
            }

            String resourceNo = evaluate(audited.resourceNo(), signature, arguments, result);

            operationLogService.record(new OperationLogEntry(
                    MDC.get(TraceIdFilter.TRACE_ID_MDC_KEY),
                    actor.userId(),
                    actor.username(),
                    audited.resource(),
                    audited.action(),
                    resourceNo,
                    error == null ? "SUCCEEDED" : "FAILED",
                    resolveClientIp(),
                    objectMapper.writeValueAsString(detail)
            ));
        } catch (RuntimeException exception) {
            LOG.warn("Operation audit advice failed", exception);
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            LOG.warn("Operation audit detail serialization failed", exception);
        }
    }

    private Actor resolveActor(
            Audited audited,
            MethodSignature signature,
            Object[] arguments
    ) {
        try {
            if (StpUtil.isLogin()) {
                Long userId = StpUtil.getLoginIdAsLong();
                String username = null;
                try {
                    username = StpUtil.getSession().getString("username");
                } catch (RuntimeException ignored) {
                    username = null;
                }
                return new Actor(userId, username);
            }
        } catch (RuntimeException ignored) {
            LOG.debug("No active session while writing operation log");
        }
        return new Actor(null, evaluate(audited.actor(), signature, arguments, null));
    }

    private Map<String, Object> parameterSnapshot(
            MethodSignature signature,
            Object[] arguments
    ) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        String[] names = signature.getParameterNames();
        for (int index = 0; index < arguments.length; index++) {
            String name = names != null && index < names.length && names[index] != null
                    ? names[index]
                    : "p" + index;
            JsonNode node = toNode(arguments[index]);
            if (node != null) {
                snapshot.put(name, node);
            }
        }
        return snapshot;
    }

    private JsonNode toNode(Object argument) {
        if (argument == null) {
            return null;
        }
        if (argument instanceof MultipartFile file) {
            ObjectNode node = objectMapper.createObjectNode();
            node.put("fileName", file.getOriginalFilename());
            node.put("size", file.getSize());
            return node;
        }
        if (argument instanceof HttpServletRequest || argument instanceof HttpServletResponse) {
            return null;
        }
        try {
            return maskSensitive(objectMapper.valueToTree(argument), null);
        } catch (IllegalArgumentException exception) {
            return new TextNode(truncate(String.valueOf(argument), MAX_PARAM_TEXT));
        }
    }

    private JsonNode maskSensitive(JsonNode node, String fieldName) {
        if (node == null) {
            return null;
        }
        if (fieldName != null && SENSITIVE_FIELD.matcher(fieldName).find()) {
            return new TextNode("***");
        }
        if (node.isObject()) {
            ObjectNode copy = objectMapper.createObjectNode();
            node.properties().forEach(entry ->
                    copy.set(entry.getKey(), maskSensitive(entry.getValue(), entry.getKey()))
            );
            return copy;
        }
        if (node.isArray()) {
            ArrayNode copy = objectMapper.createArrayNode();
            node.forEach(item -> copy.add(maskSensitive(item, fieldName)));
            return copy;
        }
        if (node.isTextual() && node.asText().length() > MAX_PARAM_TEXT) {
            return new TextNode(truncate(node.asText(), MAX_PARAM_TEXT) + "...");
        }
        return node;
    }

    private String evaluate(
            String expression,
            MethodSignature signature,
            Object[] arguments,
            Object result
    ) {
        if (expression == null || expression.isBlank()) {
            return null;
        }
        try {
            StandardEvaluationContext context = new StandardEvaluationContext();
            context.setVariable("result", result);
            String[] names = signature.getParameterNames();
            for (int index = 0; index < arguments.length; index++) {
                context.setVariable("p" + index, arguments[index]);
                if (names != null && index < names.length && names[index] != null) {
                    context.setVariable(names[index], arguments[index]);
                }
            }
            Object value = expressionParser.parseExpression(expression).getValue(context);
            if (value == null) {
                return null;
            }
            String text = String.valueOf(value).trim();
            return text.isEmpty() ? null : truncate(text, 100);
        } catch (RuntimeException exception) {
            LOG.debug("Audit resourceNo expression failed: {}", expression);
            return null;
        }
    }

    private String resolveClientIp() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return null;
        }
        HttpServletRequest request = servletAttributes.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private record Actor(Long userId, String username) {
    }
}
