package com.dailycollection.customer.repository;

import com.dailycollection.customer.entity.Customer;
import com.dailycollection.customer.entity.CustomerStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByCustomerIdIgnoreCase(String customerId);

    boolean existsByMobile(String mobile);

    boolean existsByMobileAndIdNot(String mobile, UUID id);

    @Query(value = "SELECT COALESCE(MAX(CAST(SUBSTRING(customer_id, 4) AS UNSIGNED)), 0) + 1 FROM customer", nativeQuery = true)
    long nextCustomerNumber();

    @Query("""
        select customer
        from Customer customer
        where (:status is null or customer.status = :status)
          and (
              :search = ''
              or lower(customer.customerId) like lower(concat('%', :search, '%'))
              or lower(customer.fullName) like lower(concat('%', :search, '%'))
              or customer.mobile like concat('%', :search, '%')
              or customer.alternateMobile like concat('%', :search, '%')
          )
        """)
    Page<Customer> findCustomers(
        @Param("search") String search,
        @Param("status") CustomerStatus status,
        Pageable pageable
    );
}
