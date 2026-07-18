package com.dailycollection.bachat.repository;

import com.dailycollection.bachat.entity.BachatClosure;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BachatClosureRepository extends JpaRepository<BachatClosure, UUID> {

    Optional<BachatClosure> findByAccountId(UUID accountId);

    boolean existsByAccountId(UUID accountId);
}
