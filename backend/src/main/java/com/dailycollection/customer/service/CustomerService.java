package com.dailycollection.customer.service;

import com.dailycollection.common.audit.AuditService;
import com.dailycollection.common.pagination.PageResponse;
import com.dailycollection.customer.dto.CreateCustomerRequest;
import com.dailycollection.customer.dto.CustomerResponse;
import com.dailycollection.customer.dto.UpdateCustomerRequest;
import com.dailycollection.customer.entity.Customer;
import com.dailycollection.customer.entity.CustomerStatus;
import com.dailycollection.customer.repository.CustomerRepository;
import com.dailycollection.exception.ApiException;
import com.dailycollection.exception.ConflictException;
import com.dailycollection.exception.ResourceNotFoundException;
import com.dailycollection.security.CurrentUserPrincipal;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
        "customerId",
        "fullName",
        "shopName",
        "mobile",
        "status",
        "createdAt",
        "updatedAt"
    );

    private final CustomerRepository customerRepository;
    private final AuditService auditService;

    @Transactional
    public CustomerResponse create(CreateCustomerRequest request, CurrentUserPrincipal actor) {
        String mobile = request.mobile().trim();
        validateMobileAvailability(mobile, null);
        validateDifferentMobileNumbers(mobile, request.alternateMobile());

        Customer customer = new Customer();
        customer.setCustomerId(generateCustomerId());
        applyDetails(
            customer,
            request.fullName(),
            request.shopName(),
            request.ownerName(),
            mobile,
            request.alternateMobile(),
            request.address(),
            request.aadhaarNumber(),
            request.panNumber(),
            request.photoUrl(),
            request.notes()
        );
        customer.setStatus(CustomerStatus.ACTIVE);
        customer.setCreatedBy(actor.getId());

        Customer saved = customerRepository.saveAndFlush(customer);
        auditService.record(actor.getId(), actor.getUsername(), "CUSTOMER_CREATED " + saved.getCustomerId());
        return toResponse(saved);
    }

    @Transactional
    public CustomerResponse update(
        String customerId,
        UpdateCustomerRequest request,
        CurrentUserPrincipal actor
    ) {
        Customer customer = findCustomer(customerId);
        String mobile = request.mobile().trim();
        validateMobileAvailability(mobile, customer.getId());
        validateDifferentMobileNumbers(mobile, request.alternateMobile());

        applyDetails(
            customer,
            request.fullName(),
            request.shopName(),
            request.ownerName(),
            mobile,
            request.alternateMobile(),
            request.address(),
            request.aadhaarNumber(),
            request.panNumber(),
            request.photoUrl(),
            request.notes()
        );
        Customer saved = customerRepository.saveAndFlush(customer);
        auditService.record(actor.getId(), actor.getUsername(), "CUSTOMER_UPDATED " + saved.getCustomerId());
        return toResponse(saved);
    }

    @Transactional
    public CustomerResponse softDelete(String customerId, CurrentUserPrincipal actor) {
        Customer customer = findCustomer(customerId);
        if (customer.getStatus() != CustomerStatus.INACTIVE) {
            customer.setStatus(CustomerStatus.INACTIVE);
            auditService.record(actor.getId(), actor.getUsername(), "CUSTOMER_DEACTIVATED " + customer.getCustomerId());
        }
        return toResponse(customerRepository.saveAndFlush(customer));
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(String customerId) {
        return toResponse(findCustomer(customerId));
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> list(
        String search,
        CustomerStatus status,
        int page,
        int size,
        String sortBy,
        String direction
    ) {
        String validatedSortField = validateSortField(sortBy);
        Sort.Direction sortDirection = parseSortDirection(direction);
        PageRequest pageRequest = PageRequest.of(
            page,
            size,
            Sort.by(sortDirection, validatedSortField)
        );
        Page<CustomerResponse> customers = customerRepository.findCustomers(
            normalizeSearch(search),
            status,
            pageRequest
        ).map(this::toResponse);
        return PageResponse.from(customers);
    }

    private String generateCustomerId() {
        long number = customerRepository.nextCustomerNumber();
        return "SBG" + String.format(Locale.ROOT, "%04d", number);
    }

    private Customer findCustomer(String customerId) {
        return customerRepository.findByCustomerIdIgnoreCase(customerId.trim())
            .orElseThrow(() -> new ResourceNotFoundException("Customer was not found."));
    }

    private void validateMobileAvailability(String mobile, java.util.UUID existingCustomerId) {
        boolean duplicate = existingCustomerId == null
            ? customerRepository.existsByMobile(mobile)
            : customerRepository.existsByMobileAndIdNot(mobile, existingCustomerId);
        if (duplicate) {
            throw new ConflictException("A customer with this mobile number already exists.");
        }
    }

    private void validateDifferentMobileNumbers(String mobile, String alternateMobile) {
        String normalizedAlternate = optionalText(alternateMobile);
        if (normalizedAlternate != null && normalizedAlternate.equals(mobile)) {
            throw new ConflictException("Alternate mobile must differ from the primary mobile number.");
        }
    }

    private void applyDetails(
        Customer customer,
        String fullName,
        String shopName,
        String ownerName,
        String mobile,
        String alternateMobile,
        String address,
        String aadhaarNumber,
        String panNumber,
        String photoUrl,
        String notes
    ) {
        customer.setFullName(fullName.trim().replaceAll("\\s+", " "));
        customer.setShopName(shopName.trim().replaceAll("\\s+", " "));
        customer.setOwnerName(ownerName.trim().replaceAll("\\s+", " "));
        customer.setMobile(mobile);
        customer.setAlternateMobile(optionalText(alternateMobile));
        customer.setAddress(address.trim());
        customer.setAadhaarNumber(optionalText(aadhaarNumber));
        String normalizedPan = optionalText(panNumber);
        customer.setPanNumber(normalizedPan == null ? null : normalizedPan.toUpperCase(Locale.ROOT));
        customer.setPhotoUrl(optionalText(photoUrl));
        customer.setNotes(optionalText(notes));
    }

    private String validateSortField(String sortBy) {
        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "INVALID_SORT_FIELD",
                "Unsupported customer sort field."
            );
        }
        return sortBy;
    }

    private Sort.Direction parseSortDirection(String direction) {
        if ("asc".equalsIgnoreCase(direction)) {
            return Sort.Direction.ASC;
        }
        if ("desc".equalsIgnoreCase(direction)) {
            return Sort.Direction.DESC;
        }
        throw new ApiException(
            HttpStatus.BAD_REQUEST,
            "INVALID_SORT_DIRECTION",
            "Sort direction must be asc or desc."
        );
    }

    private String normalizeSearch(String search) {
        if (search == null || search.isBlank()) {
            return "";
        }
        return search.trim();
    }

    private String optionalText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(
            customer.getId(),
            customer.getCustomerId(),
            customer.getFullName(),
            customer.getShopName(),
            customer.getOwnerName(),
            customer.getMobile(),
            customer.getAlternateMobile(),
            customer.getAddress(),
            customer.getAadhaarNumber(),
            customer.getPanNumber(),
            customer.getPhotoUrl(),
            customer.getStatus(),
            customer.getCreatedAt(),
            customer.getUpdatedAt(),
            customer.getCreatedBy(),
            customer.getNotes()
        );
    }
}
