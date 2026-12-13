<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowRight,
  Boxes,
  LockKeyhole,
  PackageCheck,
  ShoppingCart,
  UserRound,
} from '@lucide/vue'
import BrandMark from '@/components/BrandMark.vue'
import { ApiError } from '@/api/client'
import { useSessionStore } from '@/stores/session'

const router = useRouter()
const route = useRoute()
const session = useSessionStore()

const form = reactive({
  username: 'admin',
  password: '',
})
const submitting = ref(false)
const errorMessage = ref('')
const errorTraceId = ref('')

async function submit(): Promise<void> {
  if (!form.username.trim() || !form.password) {
    errorMessage.value = '请输入账号和密码'
    return
  }

  submitting.value = true
  errorMessage.value = ''
  errorTraceId.value = ''

  try {
    await session.login(form.username.trim(), form.password)
    const target =
      typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.replace(target)
  } catch (error) {
    if (error instanceof ApiError) {
      errorMessage.value = error.message
      errorTraceId.value = error.traceId || ''
    } else {
      errorMessage.value = '无法连接到服务，请确认容器状态'
    }
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <section class="login-context">
      <BrandMark />

      <div class="context-copy">
        <p class="context-kicker">ERP · WMS · OMS</p>
        <h1>把采购、库存与订单履约放进同一条业务链。</h1>
        <p>
          FlowNex 面向单组织、单仓运营，当前已接入身份认证与基础设施监控。
        </p>
      </div>

      <div class="process-rail" aria-label="核心业务流程">
        <div class="process-step">
          <span class="step-icon"><ShoppingCart :size="17" /></span>
          <div>
            <strong>采购入库</strong>
            <small>供应商、收货、上架</small>
          </div>
          <span class="step-number mono">01</span>
        </div>
        <div class="process-line" />
        <div class="process-step">
          <span class="step-icon"><Boxes :size="17" /></span>
          <div>
            <strong>库存分配</strong>
            <small>库位、占用、可用量</small>
          </div>
          <span class="step-number mono">02</span>
        </div>
        <div class="process-line" />
        <div class="process-step">
          <span class="step-icon"><PackageCheck :size="17" /></span>
          <div>
            <strong>订单履约</strong>
            <small>拣货、复核、发货</small>
          </div>
          <span class="step-number mono">03</span>
        </div>
      </div>

      <div class="context-foot">
        <span>FLOWNEX OPERATIONS CONSOLE</span>
        <span class="mono">v0.1.0</span>
      </div>
    </section>

    <section class="login-panel">
      <div class="mobile-brand">
        <BrandMark inverse />
      </div>

      <div class="login-form-wrap">
        <div class="login-heading">
          <p class="login-eyebrow">运营中台</p>
          <h2>登录 FlowNex</h2>
          <p>使用系统账号进入运营工作台。</p>
        </div>

        <a-alert
          v-if="errorMessage"
          class="login-alert"
          type="error"
          show-icon
          :message="errorMessage"
        >
          <template v-if="errorTraceId" #description>
            <span class="mono">Trace: {{ errorTraceId }}</span>
          </template>
        </a-alert>

        <a-form layout="vertical" :model="form" @finish="submit">
          <a-form-item label="账号" name="username">
            <a-input
              v-model:value="form.username"
              size="large"
              autocomplete="username"
              placeholder="请输入账号"
            >
              <template #prefix><UserRound :size="16" /></template>
            </a-input>
          </a-form-item>

          <a-form-item label="密码" name="password">
            <a-input-password
              v-model:value="form.password"
              size="large"
              autocomplete="current-password"
              placeholder="请输入密码"
            >
              <template #prefix><LockKeyhole :size="16" /></template>
            </a-input-password>
          </a-form-item>

          <a-button
            class="login-submit"
            type="primary"
            size="large"
            html-type="submit"
            :loading="submitting"
            block
          >
            <span>进入工作台</span>
            <ArrowRight v-if="!submitting" :size="17" />
          </a-button>
        </a-form>

        <div class="demo-account">
          <div>
            <span>本地默认账号</span>
            <code class="mono">admin / flownex_dev_admin</code>
          </div>
          <button
            type="button"
            @click="
              form.username = 'admin';
              form.password = 'flownex_dev_admin'
            "
          >
            填入
          </button>
        </div>

        <p class="security-note">
          密码仅以 BCrypt 哈希存储，部署到共享环境前请覆盖默认密码。
        </p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.login-page {
  display: grid;
  min-height: 100vh;
  grid-template-columns: minmax(420px, 0.95fr) minmax(480px, 1.05fr);
  background: #ffffff;
}

.login-context {
  display: flex;
  min-height: 100vh;
  flex-direction: column;
  padding: clamp(28px, 4vw, 54px);
  background-color: var(--brand-900);
  background-image: radial-gradient(
    rgba(220, 239, 230, 0.09) 0.7px,
    transparent 0.7px
  );
  background-size: 18px 18px;
  color: #eef6f1;
}

.context-copy {
  max-width: 520px;
  margin: auto 0 46px;
}

.context-kicker {
  margin: 0 0 20px;
  color: #8fd0b3;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.16em;
}

.context-copy h1 {
  max-width: 500px;
  margin: 0;
  font-size: clamp(32px, 4vw, 54px);
  font-weight: 680;
  line-height: 1.16;
  letter-spacing: -0.02em;
}

.context-copy > p:last-child {
  max-width: 470px;
  margin: 22px 0 0;
  color: rgba(234, 243, 237, 0.62);
  font-size: 14px;
  line-height: 1.8;
}

.process-rail {
  max-width: 530px;
  padding: 16px;
  border: 1px solid rgba(220, 239, 230, 0.14);
  border-radius: 7px;
  background: rgba(10, 25, 18, 0.22);
}

.process-step {
  display: grid;
  grid-template-columns: 34px 1fr auto;
  align-items: center;
  gap: 11px;
  min-height: 44px;
}

.step-icon {
  display: grid;
  width: 30px;
  height: 30px;
  place-items: center;
  border: 1px solid rgba(143, 208, 179, 0.18);
  border-radius: 5px;
  color: #9ed7bb;
}

.process-step div {
  display: grid;
  gap: 1px;
}

.process-step strong {
  font-size: 12px;
  font-weight: 620;
}

.process-step small {
  color: rgba(234, 243, 237, 0.42);
  font-size: 10px;
}

.step-number {
  color: rgba(234, 243, 237, 0.28);
  font-size: 10px;
}

.process-line {
  width: 1px;
  height: 10px;
  margin-left: 15px;
  background: rgba(220, 239, 230, 0.14);
}

.context-foot {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  margin-top: 28px;
  color: rgba(234, 243, 237, 0.32);
  font-size: 9px;
  letter-spacing: 0.1em;
}

.login-panel {
  display: grid;
  min-height: 100vh;
  place-items: center;
  padding: 40px;
  background: #ffffff;
}

.mobile-brand {
  display: none;
}

.login-form-wrap {
  width: min(100%, 420px);
}

.login-heading {
  margin-bottom: 30px;
}

.login-eyebrow {
  margin: 0 0 11px;
  color: var(--brand-700);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.login-heading h2 {
  margin: 0;
  font-size: 31px;
  font-weight: 680;
  line-height: 1.2;
  letter-spacing: -0.015em;
}

.login-heading > p:last-child {
  margin: 9px 0 0;
  color: var(--ink-500);
  font-size: 13px;
}

.login-alert {
  margin-bottom: 18px;
}

.login-submit {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 44px;
  margin-top: 4px;
  font-size: 14px;
  font-weight: 620;
}

.demo-account {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-top: 22px;
  padding: 12px 13px;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: #f7f9f8;
}

.demo-account div {
  display: grid;
  gap: 3px;
}

.demo-account span {
  color: var(--ink-500);
  font-size: 10px;
}

.demo-account code {
  color: var(--ink-900);
  font-size: 11px;
}

.demo-account button {
  flex: 0 0 auto;
  padding: 4px 9px;
  border: 1px solid #c8d3cc;
  border-radius: 4px;
  background: #ffffff;
  color: var(--brand-700);
  font-size: 11px;
  cursor: pointer;
}

.security-note {
  margin: 16px 0 0;
  color: #89938e;
  font-size: 10px;
  line-height: 1.65;
}

:deep(.ant-form-item-label > label) {
  color: var(--ink-700);
  font-size: 12px;
  font-weight: 620;
}

:deep(.ant-input-affix-wrapper) {
  font-size: 13px;
}

:deep(.ant-input-prefix) {
  margin-right: 9px;
  color: #84918a;
}

@media (max-width: 900px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .login-context {
    display: none;
  }

  .login-panel {
    position: relative;
    place-items: start center;
    padding: 106px 22px 32px;
    background:
      linear-gradient(var(--brand-900), var(--brand-900)) top / 100% 82px
        no-repeat,
      #ffffff;
  }

  .mobile-brand {
    position: absolute;
    top: 24px;
    left: 22px;
    display: block;
  }

  .login-form-wrap {
    width: min(100%, 460px);
  }
}

@media (max-width: 520px) {
  .login-panel {
    padding-right: 18px;
    padding-left: 18px;
  }

  .login-heading h2 {
    font-size: 27px;
  }

  .demo-account {
    align-items: flex-start;
  }
}
</style>
