package com.flownex.masterdata.application;

import com.flownex.masterdata.api.MasterDataDtos.UpsertLocationRequest;
import com.flownex.masterdata.api.MasterDataDtos.UpsertProductRequest;
import com.flownex.masterdata.api.MasterDataDtos.UpsertSkuRequest;
import com.flownex.masterdata.api.MasterDataDtos.UpsertSupplierRequest;
import com.flownex.masterdata.api.MasterDataDtos.UpsertWarehouseRequest;
import com.flownex.masterdata.domain.MasterDataViews.LocationView;
import com.flownex.masterdata.domain.MasterDataViews.MasterDataOptions;
import com.flownex.masterdata.domain.MasterDataViews.OrganizationView;
import com.flownex.masterdata.domain.MasterDataViews.ProductView;
import com.flownex.masterdata.domain.MasterDataViews.SkuView;
import com.flownex.masterdata.domain.MasterDataViews.SupplierView;
import com.flownex.masterdata.domain.MasterDataViews.WarehouseView;
import com.flownex.masterdata.infrastructure.MasterDataMapper;
import com.flownex.shared.api.BusinessException;
import com.flownex.shared.api.PageResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MasterDataService {

    private final MasterDataMapper mapper;

    public MasterDataService(MasterDataMapper mapper) {
        this.mapper = mapper;
    }

    public OrganizationView currentOrganization() {
        return mapper.findCurrentOrganization()
                .orElseThrow(() -> BusinessException.notFound(
                        "ORG_NOT_FOUND",
                        "No active organization exists"
                ));
    }

    public MasterDataOptions options() {
        return new MasterDataOptions(
                mapper.findWarehouseOptions(),
                mapper.findLocationOptions(),
                mapper.findSkuOptions(),
                mapper.findSupplierOptions()
        );
    }

    public PageResponse<WarehouseView> warehouses(
            String keyword,
            String status,
            int page,
            int pageSize
    ) {
        String normalizedKeyword = normalizeKeyword(keyword);
        String normalizedStatus = normalizeStatus(status);
        return new PageResponse<>(
                mapper.findWarehouses(
                        normalizedKeyword,
                        normalizedStatus,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countWarehouses(normalizedKeyword, normalizedStatus),
                page,
                pageSize
        );
    }

    @Transactional
    public WarehouseView createWarehouse(UpsertWarehouseRequest request, long actorId) {
        OrganizationView organization = currentOrganization();
        long orgId = Long.parseLong(organization.id());
        String status = normalizeStatusOrDefault(request.status());
        requireSingleActiveWarehouse(orgId, status, null);
        try {
            mapper.insertWarehouse(
                    orgId,
                    normalizeCode(request.code()),
                    request.name().trim(),
                    status,
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw warehouseConstraintViolation(exception);
        }
        return mapper.findWarehouses(request.code().trim(), "", 1, 0).stream()
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public WarehouseView updateWarehouse(
            long id,
            UpsertWarehouseRequest request,
            long actorId
    ) {
        WarehouseView existing = mapper.findWarehouse(id)
                .orElseThrow(() -> BusinessException.notFound(
                        "WAREHOUSE_NOT_FOUND",
                        "Warehouse does not exist"
                ));
        String status = normalizeStatusOrExisting(request.status(), "ACTIVE");
        requireSingleActiveWarehouse(Long.parseLong(existing.orgId()), status, id);
        try {
            mapper.updateWarehouse(
                    id,
                    normalizeCode(request.code()),
                    request.name().trim(),
                    status,
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw warehouseConstraintViolation(exception);
        }
        return mapper.findWarehouse(id).orElseThrow();
    }

    public PageResponse<LocationView> locations(
            Long warehouseId,
            String keyword,
            String status,
            int page,
            int pageSize
    ) {
        String normalizedKeyword = normalizeKeyword(keyword);
        String normalizedStatus = normalizeStatus(status);
        return new PageResponse<>(
                mapper.findLocations(
                        warehouseId,
                        normalizedKeyword,
                        normalizedStatus,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countLocations(warehouseId, normalizedKeyword, normalizedStatus),
                page,
                pageSize
        );
    }

    @Transactional
    public LocationView createLocation(UpsertLocationRequest request, long actorId) {
        long warehouseId = parseId(request.warehouseId(), "WAREHOUSE_NOT_FOUND");
        if (!mapper.warehouseIsActive(warehouseId)) {
            throw BusinessException.badRequest("WAREHOUSE_INACTIVE", "Warehouse is not active");
        }
        try {
            mapper.insertLocation(
                    warehouseId,
                    normalizeCode(request.code()),
                    request.name().trim(),
                    normalizeStatusOrDefault(request.status()),
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw duplicate("LOCATION_CODE_EXISTS", "Location code already exists in warehouse");
        }
        return mapper.findLocations(warehouseId, request.code().trim(), "", 1, 0).stream()
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public LocationView updateLocation(
            long id,
            UpsertLocationRequest request,
            long actorId
    ) {
        mapper.findLocation(id)
                .orElseThrow(() -> BusinessException.notFound(
                        "LOCATION_NOT_FOUND",
                        "Location does not exist"
                ));
        long warehouseId = parseId(request.warehouseId(), "WAREHOUSE_NOT_FOUND");
        if (!mapper.warehouseIsActive(warehouseId)) {
            throw BusinessException.badRequest("WAREHOUSE_INACTIVE", "Warehouse is not active");
        }
        try {
            mapper.updateLocation(
                    id,
                    warehouseId,
                    normalizeCode(request.code()),
                    request.name().trim(),
                    normalizeStatusOrExisting(request.status(), "ACTIVE"),
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw duplicate("LOCATION_CODE_EXISTS", "Location code already exists in warehouse");
        }
        return mapper.findLocation(id).orElseThrow();
    }

    public PageResponse<ProductView> products(
            String keyword,
            String status,
            int page,
            int pageSize
    ) {
        String normalizedKeyword = normalizeKeyword(keyword);
        String normalizedStatus = normalizeStatus(status);
        return new PageResponse<>(
                mapper.findProducts(
                        normalizedKeyword,
                        normalizedStatus,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countProducts(normalizedKeyword, normalizedStatus),
                page,
                pageSize
        );
    }

    @Transactional
    public ProductView createProduct(UpsertProductRequest request, long actorId) {
        try {
            mapper.insertProduct(
                    normalizeCode(request.code()),
                    request.name().trim(),
                    normalizeStatusOrDefault(request.status()),
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw duplicate("PRODUCT_CODE_EXISTS", "Product code already exists");
        }
        return mapper.findProducts(request.code().trim(), "", 1, 0).stream()
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public ProductView updateProduct(
            long id,
            UpsertProductRequest request,
            long actorId
    ) {
        mapper.findProduct(id)
                .orElseThrow(() -> BusinessException.notFound(
                        "PRODUCT_NOT_FOUND",
                        "Product does not exist"
                ));
        try {
            mapper.updateProduct(
                    id,
                    normalizeCode(request.code()),
                    request.name().trim(),
                    normalizeStatusOrExisting(request.status(), "ACTIVE"),
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw duplicate("PRODUCT_CODE_EXISTS", "Product code already exists");
        }
        return mapper.findProduct(id).orElseThrow();
    }

    public PageResponse<SkuView> skus(
            Long productId,
            String keyword,
            String status,
            int page,
            int pageSize
    ) {
        String normalizedKeyword = normalizeKeyword(keyword);
        String normalizedStatus = normalizeStatus(status);
        return new PageResponse<>(
                mapper.findSkus(
                        productId,
                        normalizedKeyword,
                        normalizedStatus,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countSkus(productId, normalizedKeyword, normalizedStatus),
                page,
                pageSize
        );
    }

    @Transactional
    public SkuView createSku(UpsertSkuRequest request, long actorId) {
        long productId = parseId(request.productId(), "PRODUCT_NOT_FOUND");
        mapper.findProduct(productId)
                .orElseThrow(() -> BusinessException.notFound(
                        "PRODUCT_NOT_FOUND",
                        "Product does not exist"
                ));
        try {
            mapper.insertSku(
                    productId,
                    normalizeCode(request.code()),
                    request.name().trim(),
                    blankToNull(request.specification()),
                    blankToNull(request.barcode()),
                    request.unit().trim(),
                    normalizeStatusOrDefault(request.status()),
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw duplicate("SKU_CODE_OR_BARCODE_EXISTS", "SKU code or barcode already exists");
        }
        return mapper.findSkus(productId, request.code().trim(), "", 1, 0).stream()
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public SkuView updateSku(long id, UpsertSkuRequest request, long actorId) {
        mapper.findSku(id)
                .orElseThrow(() -> BusinessException.notFound(
                        "SKU_NOT_FOUND",
                        "SKU does not exist"
                ));
        long productId = parseId(request.productId(), "PRODUCT_NOT_FOUND");
        mapper.findProduct(productId)
                .orElseThrow(() -> BusinessException.notFound(
                        "PRODUCT_NOT_FOUND",
                        "Product does not exist"
                ));
        try {
            mapper.updateSku(
                    id,
                    productId,
                    normalizeCode(request.code()),
                    request.name().trim(),
                    blankToNull(request.specification()),
                    blankToNull(request.barcode()),
                    request.unit().trim(),
                    normalizeStatusOrExisting(request.status(), "ACTIVE"),
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw duplicate("SKU_CODE_OR_BARCODE_EXISTS", "SKU code or barcode already exists");
        }
        return mapper.findSku(id).orElseThrow();
    }

    public PageResponse<SupplierView> suppliers(
            String keyword,
            String status,
            int page,
            int pageSize
    ) {
        String normalizedKeyword = normalizeKeyword(keyword);
        String normalizedStatus = normalizeStatus(status);
        return new PageResponse<>(
                mapper.findSuppliers(
                        normalizedKeyword,
                        normalizedStatus,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countSuppliers(normalizedKeyword, normalizedStatus),
                page,
                pageSize
        );
    }

    @Transactional
    public SupplierView createSupplier(UpsertSupplierRequest request, long actorId) {
        try {
            mapper.insertSupplier(
                    normalizeCode(request.code()),
                    request.name().trim(),
                    blankToNull(request.contactName()),
                    blankToNull(request.phone()),
                    normalizeStatusOrDefault(request.status()),
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw duplicate("SUPPLIER_CODE_EXISTS", "Supplier code already exists");
        }
        return mapper.findSuppliers(request.code().trim(), "", 1, 0).stream()
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public SupplierView updateSupplier(
            long id,
            UpsertSupplierRequest request,
            long actorId
    ) {
        mapper.findSupplier(id)
                .orElseThrow(() -> BusinessException.notFound(
                        "SUPPLIER_NOT_FOUND",
                        "Supplier does not exist"
                ));
        try {
            mapper.updateSupplier(
                    id,
                    normalizeCode(request.code()),
                    request.name().trim(),
                    blankToNull(request.contactName()),
                    blankToNull(request.phone()),
                    normalizeStatusOrExisting(request.status(), "ACTIVE"),
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw duplicate("SUPPLIER_CODE_EXISTS", "Supplier code already exists");
        }
        return mapper.findSupplier(id).orElseThrow();
    }

    private BusinessException duplicate(String code, String message) {
        return BusinessException.conflict(code, message);
    }

    private void requireSingleActiveWarehouse(long orgId, String status, Long excludeId) {
        if (!"ACTIVE".equals(status)) {
            return;
        }
        if (mapper.countActiveWarehouses(orgId, excludeId) > 0) {
            throw BusinessException.conflict(
                    "WAREHOUSE_ACTIVE_LIMIT",
                    "Only one active warehouse is allowed for the current organization"
            );
        }
    }

    private BusinessException warehouseConstraintViolation(
            DataIntegrityViolationException exception
    ) {
        Throwable cause = exception.getMostSpecificCause();
        String message = cause == null ? null : cause.getMessage();
        if (message != null && message.contains("uq_md_warehouse_active_per_org")) {
            return BusinessException.conflict(
                    "WAREHOUSE_ACTIVE_LIMIT",
                    "Only one active warehouse is allowed for the current organization"
            );
        }
        return duplicate("WAREHOUSE_CODE_EXISTS", "Warehouse code already exists");
    }

    private String normalizeKeyword(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizeCode(String value) {
        return value.trim().toUpperCase();
    }

    private String normalizeStatus(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String normalized = value.trim().toUpperCase();
        if (!"ACTIVE".equals(normalized) && !"INACTIVE".equals(normalized)) {
            throw BusinessException.badRequest(
                    "INVALID_STATUS",
                    "Status must be ACTIVE or INACTIVE"
            );
        }
        return normalized;
    }

    private String normalizeStatusOrDefault(String value) {
        if (value == null || value.isBlank()) {
            return "ACTIVE";
        }
        return normalizeStatus(value);
    }

    private String normalizeStatusOrExisting(String value, String existing) {
        if (value == null || value.isBlank()) {
            return existing;
        }
        return normalizeStatus(value);
    }

    private long parseId(String value, String errorCode) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw BusinessException.badRequest(errorCode, "Invalid identifier");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private int offset(int page, int pageSize) {
        return (page - 1) * pageSize;
    }
}
