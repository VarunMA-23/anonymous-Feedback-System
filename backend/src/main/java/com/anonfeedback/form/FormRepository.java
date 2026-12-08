package com.anonfeedback.form;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface FormRepository extends JpaRepository<Form, UUID> {

    Optional<Form> findBySlug(String slug);

    Optional<Form> findByAdminTokenHash(String adminTokenHash);

    boolean existsBySlug(String slug);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Form f where f.slug = :slug")
    Optional<Form> findBySlugForUpdate(@Param("slug") String slug);
}
