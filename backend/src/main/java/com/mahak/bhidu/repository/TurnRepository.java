package com.mahak.bhidu.repository;

import com.mahak.bhidu.model.Turn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TurnRepository extends JpaRepository<Turn, Long> {

    List<Turn> findByInterviewIdOrderBySeqAsc(Long interviewId);

    Optional<Turn> findTopByInterviewIdOrderBySeqDesc(Long interviewId);

    long countByInterviewId(Long interviewId);
}
