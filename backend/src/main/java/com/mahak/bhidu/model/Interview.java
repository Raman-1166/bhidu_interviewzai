package com.mahak.bhidu.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(
        name = "interview",
        indexes = @Index(name = "idx_interview_client_domain", columnList = "client_id, domain"))
public class Interview {

    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_READY_FOR_REPORT = "READY_FOR_REPORT";
    public static final String STATUS_COMPLETED = "COMPLETED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "resume_text", nullable = false, length = 32000)
    private String resumeText;

    @Column(nullable = false, length = 40)
    private String experience;

    @Column(length = 80)
    private String domain;

    @Column(name = "client_id", length = 64)
    private String clientId;

    @Column(name = "focus_topic", length = 80)
    private String focusTopic;

    @Column(name = "interview_round", length = 24)
    private String interviewRound;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Interview() {
    }

    public Interview(String resumeText, String experience, String status) {
        this(resumeText, experience, null, null, null, null, status);
    }

    public Interview(String resumeText, String experience, String domain, String status) {
        this(resumeText, experience, domain, null, null, null, status);
    }

    public Interview(String resumeText, String experience, String domain, String clientId, String focusTopic, String status) {
        this(resumeText, experience, domain, clientId, focusTopic, null, status);
    }

    public Interview(String resumeText, String experience, String domain, String clientId, String focusTopic, String interviewRound, String status) {
        this.resumeText = resumeText;
        this.experience = experience;
        this.domain = domain;
        this.clientId = clientId;
        this.focusTopic = focusTopic;
        this.interviewRound = interviewRound;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.status == null) {
            this.status = STATUS_IN_PROGRESS;
        }
    }

    public Long getId() {
        return id;
    }

    public String getResumeText() {
        return resumeText;
    }

    public String getExperience() {
        return experience;
    }

    public String getDomain() {
        return domain;
    }

    public void setDomain(String domain) {
        this.domain = domain;
    }

    public String getClientId() {
        return clientId;
    }

    public String getFocusTopic() {
        return focusTopic;
    }

    public String getInterviewRound() {
        return interviewRound;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
