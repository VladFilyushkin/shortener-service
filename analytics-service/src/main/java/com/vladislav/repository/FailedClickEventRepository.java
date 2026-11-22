package com.vladislav.repository;

import com.vladislav.entity.FailedClickEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FailedClickEventRepository extends JpaRepository<FailedClickEvent, Long> {
}
