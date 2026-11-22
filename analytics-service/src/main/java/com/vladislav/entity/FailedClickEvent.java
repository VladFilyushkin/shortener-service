package com.vladislav.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "failed_click_events")
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class FailedClickEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(columnDefinition = "TEXT")
    private String payload;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "original_topic")
    private String originalTopic;

    @Column(name = "failed_at", nullable = false)
    private Instant failedAt;
}
