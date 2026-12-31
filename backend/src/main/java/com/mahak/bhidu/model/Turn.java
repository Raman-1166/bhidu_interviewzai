package com.mahak.bhidu.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "turn",
        uniqueConstraints = @UniqueConstraint(name = "uk_turn_interview_seq", columnNames = {"interview_id", "seq"}))
public class Turn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = 2000)
    private String question;

    @Column(length = 10000)
    private String answer;

    @Column
    private Integer score;

    @Column(length = 2000)
    private String feedback;

    @Column(length = 2000)
    private String gap;

    protected Turn() {
    }

    public Turn(Interview interview, int seq, String question) {
        this.interview = interview;
        this.seq = seq;
        this.question = question;
    }

    public void recordEvaluation(String answer, int score, String feedback, String gap) {
        this.answer = answer;
        this.score = score;
        this.feedback = feedback;
        this.gap = gap;
    }

    public Long getId() {
        return id;
    }

    public Interview getInterview() {
        return interview;
    }

    public int getSeq() {
        return seq;
    }

    public String getQuestion() {
        return question;
    }

    public String getAnswer() {
        return answer;
    }

    public Integer getScore() {
        return score;
    }

    public String getFeedback() {
        return feedback;
    }

    public String getGap() {
        return gap;
    }
}
