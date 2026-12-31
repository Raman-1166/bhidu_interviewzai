package com.mahak.bhidu.controller;

import com.mahak.bhidu.dto.AnswerRequest;
import com.mahak.bhidu.dto.QuestionResponse;
import com.mahak.bhidu.dto.ReportResponse;
import com.mahak.bhidu.dto.StartRequest;
import com.mahak.bhidu.service.ClientIpResolver;
import com.mahak.bhidu.service.InterviewService;
import com.mahak.bhidu.service.ReportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/interviews")
public class InterviewController {

    private final InterviewService interviewService;
    private final ReportService reportService;
    private final ClientIpResolver clientIpResolver;

    public InterviewController(
            InterviewService interviewService,
            ReportService reportService,
            ClientIpResolver clientIpResolver) {
        this.interviewService = interviewService;
        this.reportService = reportService;
        this.clientIpResolver = clientIpResolver;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionResponse start(@Valid @RequestBody StartRequest request, HttpServletRequest httpRequest) {
        return interviewService.startInterview(request, clientIpResolver.resolve(httpRequest));
    }

    @PostMapping("/{id}/answers")
    public QuestionResponse answer(@PathVariable Long id, @Valid @RequestBody AnswerRequest request) {
        return interviewService.submitAnswer(id, request);
    }

    @PostMapping("/{id}/finish")
    public ReportResponse finish(@PathVariable Long id) {
        return reportService.finishAndGenerateReport(id);
    }

    @GetMapping("/{id}/report")
    public ReportResponse report(@PathVariable Long id) {
        return reportService.getSavedReport(id);
    }
}
