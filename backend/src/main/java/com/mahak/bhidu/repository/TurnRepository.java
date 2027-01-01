package com.mahak.bhidu.repository;

import com.mahak.bhidu.model.Turn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TurnRepository extends JpaRepository<Turn, Long> {

    List<Turn> findByInterviewIdOrderBySeqAsc(Long interviewId);

    Optional<Turn> findTopByInterviewIdOrderBySeqDesc(Long interviewId);

    long countByInterviewId(Long interviewId);

    @Query("""
            select t from Turn t join fetch t.interview i
            where i.clientId = :clientId and lower(i.domain) = lower(:domain)
            """)
    List<Turn> findHistoryByClientIdAndDomain(@Param("clientId") String clientId, @Param("domain") String domain);
}
