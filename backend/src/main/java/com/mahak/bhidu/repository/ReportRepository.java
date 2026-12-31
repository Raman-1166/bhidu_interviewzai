package com.mahak.bhidu.repository;

import com.mahak.bhidu.model.Report;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReportRepository extends JpaRepository<Report, Long> {

    Optional<Report> findByInterviewId(Long interviewId);
}
