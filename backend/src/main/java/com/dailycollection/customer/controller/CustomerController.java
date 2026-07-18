package com.dailycollection.customer.controller;

import com.dailycollection.common.pagination.PageResponse;
import com.dailycollection.common.response.ApiResponse;
import com.dailycollection.customer.dto.CreateCustomerRequest;
import com.dailycollection.customer.dto.CustomerResponse;
import com.dailycollection.customer.dto.UpdateCustomerRequest;
import com.dailycollection.customer.entity.CustomerStatus;
import com.dailycollection.customer.service.CustomerService;
import com.dailycollection.security.CurrentUserPrincipal;
import com.dailycollection.util.RequestContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;
    private final RequestContext requestContext;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CustomerResponse>> create(
        @Valid @RequestBody CreateCustomerRequest request,
        @AuthenticationPrincipal CurrentUserPrincipal actor
    ) {
        CustomerResponse customer = customerService.create(request, actor);
        return ResponseEntity
            .created(URI.create("/api/customers/" + customer.customerId()))
            .body(ApiResponse.success(requestContext.requestId(), "Customer created.", customer));
    }

    @PutMapping("/{customerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CustomerResponse>> update(
        @PathVariable @NotBlank @Size(max = 20) String customerId,
        @Valid @RequestBody UpdateCustomerRequest request,
        @AuthenticationPrincipal CurrentUserPrincipal actor
    ) {
        return ResponseEntity.ok(
            ApiResponse.success(
                requestContext.requestId(),
                "Customer updated.",
                customerService.update(customerId, request, actor)
            )
        );
    }

    @DeleteMapping("/{customerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<CustomerResponse>> softDelete(
        @PathVariable @NotBlank @Size(max = 20) String customerId,
        @AuthenticationPrincipal CurrentUserPrincipal actor
    ) {
        return ResponseEntity.ok(
            ApiResponse.success(
                requestContext.requestId(),
                "Customer deactivated.",
                customerService.softDelete(customerId, actor)
            )
        );
    }

    @GetMapping("/{customerId}")
    public ResponseEntity<ApiResponse<CustomerResponse>> get(
        @PathVariable @NotBlank @Size(max = 20) String customerId
    ) {
        return ResponseEntity.ok(
            ApiResponse.success(
                requestContext.requestId(),
                "Customer loaded.",
                customerService.get(customerId)
            )
        );
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<CustomerResponse>>> list(
        @RequestParam(required = false) @Size(max = 160) String search,
        @RequestParam(required = false) CustomerStatus status,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue = "createdAt") String sortBy,
        @RequestParam(defaultValue = "desc") String direction
    ) {
        return ResponseEntity.ok(
            ApiResponse.success(
                requestContext.requestId(),
                "Customers loaded.",
                customerService.list(search, status, page, size, sortBy, direction)
            )
        );
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<PageResponse<CustomerResponse>>> search(
        @RequestParam @NotBlank @Size(max = 160) String query,
        @RequestParam(required = false) CustomerStatus status,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size,
        @RequestParam(defaultValue = "fullName") String sortBy,
        @RequestParam(defaultValue = "asc") String direction
    ) {
        return ResponseEntity.ok(
            ApiResponse.success(
                requestContext.requestId(),
                "Customer search completed.",
                customerService.list(query, status, page, size, sortBy, direction)
            )
        );
    }
}
