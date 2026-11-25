package com.vladislav.repository;

import com.vladislav.entity.ClickEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {

    long countByShortCode(String shortCode);

    boolean existsByEventId(String eventId);

    Optional<ClickEvent> findFirstByShortCodeOrderByClickedAtDesc(String shortCode);


}