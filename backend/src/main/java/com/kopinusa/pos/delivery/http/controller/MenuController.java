package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.delivery.http.dto.request.MenuRequest;
import com.kopinusa.pos.delivery.http.dto.response.ApiResponse;
import com.kopinusa.pos.delivery.http.dto.response.MenuImageUploadResponse;
import com.kopinusa.pos.delivery.http.dto.response.MenuResponse;
import com.kopinusa.pos.delivery.http.middleware.security.AuthenticatedUser;
import com.kopinusa.pos.domain.model.Product;
import com.kopinusa.pos.usecase.master.MenuImageStorageUseCase;
import com.kopinusa.pos.usecase.master.MenuUseCase;
import com.kopinusa.pos.usecase.master.MenuUseCase.MenuCommand;
import com.kopinusa.pos.usecase.master.MenuUseCase.MenuItemView;
import com.kopinusa.pos.usecase.master.MenuUseCase.ModifierGroupInput;
import com.kopinusa.pos.usecase.master.MenuUseCase.ModifierInput;
import com.kopinusa.pos.usecase.security.BranchGuard;
import com.kopinusa.pos.usecase.security.BranchGuard.BranchContext;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/menus")
public class MenuController {

    private final MenuUseCase menuUseCase;
    private final MenuImageStorageUseCase menuImageStorageUseCase;
    private final BranchGuard branchGuard;

    public MenuController(
            MenuUseCase menuUseCase,
            MenuImageStorageUseCase menuImageStorageUseCase,
            BranchGuard branchGuard
    ) {
        this.menuUseCase = menuUseCase;
        this.menuImageStorageUseCase = menuImageStorageUseCase;
        this.branchGuard = branchGuard;
    }

    @GetMapping
    public ApiResponse<List<MenuResponse>> listMenus(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        String requestedBranch = branchHeader != null && !branchHeader.isBlank() ? branchHeader : branchParam;
        BranchContext branchContext = branchGuard.resolveMonitoringBranch(
                principal.role(),
                principal.assignedBranchId(),
                requestedBranch
        );
        List<MenuResponse> items = menuUseCase.listMenus(categoryId, activeOnly, branchContext)
                .stream()
                .map(v -> MenuResponse.from(v.product(), v.stockQty()))
                .toList();
        return ApiResponse.ok("Menus retrieved", items);
    }

    @GetMapping("/{id}")
    public ApiResponse<MenuResponse> getMenu(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID id,
            @RequestHeader(value = "X-Branch-Id", required = false) String branchHeader,
            @RequestParam(value = "branchId", required = false) String branchParam
    ) {
        String requestedBranch = branchHeader != null && !branchHeader.isBlank() ? branchHeader : branchParam;
        BranchContext branchContext = branchGuard.resolveMonitoringBranch(
                principal.role(),
                principal.assignedBranchId(),
                requestedBranch
        );
        MenuItemView item = menuUseCase.getMenu(id, branchContext);
        return ApiResponse.ok("Menu retrieved", MenuResponse.from(item.product(), item.stockQty()));
    }

    @PostMapping(value = "/upload-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<MenuImageUploadResponse> uploadMenuImage(@RequestParam("file") MultipartFile file) {
        String imagePath = menuImageStorageUseCase.storeMenuImage(file);
        return ApiResponse.ok("Menu image uploaded", new MenuImageUploadResponse(imagePath));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<MenuResponse> createMenu(@Valid @RequestBody MenuRequest request) {
        Product created = menuUseCase.createMenu(toCommand(request));
        return ApiResponse.ok("Menu created", MenuResponse.from(created, 0));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<MenuResponse> updateMenu(
            @PathVariable UUID id,
            @Valid @RequestBody MenuRequest request
    ) {
        Product updated = menuUseCase.updateMenu(id, toCommand(request));
        return ApiResponse.ok("Menu updated", MenuResponse.from(updated, 0));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ApiResponse<Void> deleteMenu(@PathVariable UUID id) {
        menuUseCase.deleteMenu(id);
        return ApiResponse.ok("Menu archived", null);
    }

    private MenuCommand toCommand(MenuRequest request) {
        List<ModifierGroupInput> groups = request.modifierGroups() == null
                ? List.of()
                : request.modifierGroups().stream()
                .map(g -> new ModifierGroupInput(
                        g.name(),
                        g.selectionType(),
                        g.required() != null && g.required(),
                        g.sortOrder() == null ? 0 : g.sortOrder(),
                        g.modifiers() == null ? List.of() : g.modifiers().stream()
                                .map(m -> new ModifierInput(
                                        m.name(),
                                        m.priceDelta(),
                                        m.isDefault() != null && m.isDefault(),
                                        m.active() == null || m.active(),
                                        m.sortOrder() == null ? 0 : m.sortOrder()
                                ))
                                .toList()
                ))
                .toList();

        return new MenuCommand(
                request.categoryId(),
                request.sku(),
                request.slug(),
                request.name(),
                request.description(),
                request.sellingPrice(),
                request.costPrice(),
                request.lowStockThreshold() == null ? 5 : request.lowStockThreshold(),
                request.imagePath(),
                request.promoDiscountPercent() == null ? 0 : request.promoDiscountPercent(),
                request.active() == null || request.active(),
                groups
        );
    }
}
