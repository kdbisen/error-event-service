package com.example.errorevent.service;

import com.example.errorevent.model.ErrorSeverity;
import com.example.errorevent.model.Event;
import com.example.errorevent.model.EventType;
import com.example.errorevent.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EodReportService {

    private final EventRepository eventRepository;
    private final JavaMailSender mailSender;

    @Value("${eod-report.enabled:true}")
    private boolean enabled;

    @Value("${eod-report.recipients:}")
    private String recipientsStr;

    @Value("${eod-report.from:noreply@example.com}")
    private String fromEmail;

    @Value("${spring.mail.from:noreply@example.com}")
    private String defaultFrom;

    @Scheduled(cron = "${eod-report.schedule:0 0 18 * * ?}")
    public void generateAndSendReport() {
        if (!enabled) {
            log.debug("EOD report is disabled");
            return;
        }

        List<String> recipients = parseRecipients();
        if (recipients == null || recipients.isEmpty()) {
            log.warn("No email recipients configured for EOD report");
            return;
        }

        try {
            LocalDate today = LocalDate.now();
            Instant startOfDay = today.atStartOfDay(ZoneId.systemDefault()).toInstant();
            Instant endOfDay = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();

            List<Event> allEvents = eventRepository.findAll()
                    .stream()
                    .filter(e -> e.getType() == EventType.ERROR)
                    .filter(e -> e.getTimestamp() != null && 
                            e.getTimestamp().isAfter(startOfDay) && 
                            e.getTimestamp().isBefore(endOfDay))
                    .toList();

            if (allEvents.isEmpty()) {
                log.info("No errors found for today - skipping EOD report");
                return;
            }

            String report = generateReport(allEvents, today);
            sendEmail(report, today, allEvents.size(), recipients);

            log.info("EOD report sent successfully - {} errors", allEvents.size());

        } catch (Exception e) {
            log.error("Failed to generate/send EOD report: {}", e.getMessage(), e);
        }
    }

    private List<String> parseRecipients() {
        if (recipientsStr == null || recipientsStr.trim().isEmpty()) {
            return List.of();
        }
        return List.of(recipientsStr.split(",")).stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String generateReport(List<Event> errors, LocalDate date) {
        StringBuilder report = new StringBuilder();
        report.append("=".repeat(80)).append("\n");
        report.append("END OF DAY ERROR REPORT - ").append(date.format(DateTimeFormatter.ISO_DATE)).append("\n");
        report.append("=".repeat(80)).append("\n\n");
        report.append("Total Errors: ").append(errors.size()).append("\n\n");

        // Group by severity
        Map<ErrorSeverity, Long> bySeverity = errors.stream()
                .filter(e -> e.getSeverity() != null)
                .collect(Collectors.groupingBy(Event::getSeverity, Collectors.counting()));

        if (!bySeverity.isEmpty()) {
            report.append("Breakdown by Severity:\n");
            report.append("-".repeat(40)).append("\n");
            bySeverity.forEach((severity, count) -> 
                    report.append(String.format("  %-10s: %d\n", severity, count)));
            report.append("\n");
        }

        // Group by subType
        Map<String, Long> bySubType = errors.stream()
                .filter(e -> e.getSubType() != null)
                .collect(Collectors.groupingBy(Event::getSubType, Collectors.counting()));

        if (!bySubType.isEmpty()) {
            report.append("Top Error Types:\n");
            report.append("-".repeat(40)).append("\n");
            bySubType.entrySet().stream()
                    .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                    .limit(10)
                    .forEach(entry -> 
                            report.append(String.format("  %-30s: %d\n", entry.getKey(), entry.getValue())));
            report.append("\n");
        }

        // Detailed error list
        report.append("Error Details:\n");
        report.append("-".repeat(80)).append("\n");
        errors.forEach(error -> {
            report.append(String.format("Time: %s\n", error.getTimestamp()));
            if (error.getSeverity() != null) {
                report.append(String.format("Severity: %s | Type: %s\n", 
                        error.getSeverity(), error.getSubType()));
            }
            report.append(String.format("Message: %s\n", error.getMessage() != null ? error.getMessage() : "N/A"));
            
            if (error.getExceptionType() != null) {
                report.append(String.format("Exception: %s\n", error.getExceptionType()));
            }
            
            if (error.getCtx() != null) {
                String method = (String) error.getCtx().get("method");
                String path = (String) error.getCtx().get("path");
                if (method != null && path != null) {
                    report.append(String.format("API: %s %s\n", method, path));
                }
            }
            
            if (error.getNamespace() != null) {
                report.append(String.format("Cluster: %s | Namespace: %s | Pod: %s\n", 
                        error.getClusterName() != null ? error.getClusterName() : "N/A",
                        error.getNamespace(), 
                        error.getPodName() != null ? error.getPodName() : "N/A"));
            }
            
            if (error.getCorrelationId() != null) {
                report.append(String.format("Correlation ID: %s\n", error.getCorrelationId()));
            }
            
            report.append("-".repeat(80)).append("\n\n");
        });

        return report.toString();
    }

    private void sendEmail(String report, LocalDate date, int errorCount, List<String> recipients) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail.isEmpty() ? defaultFrom : fromEmail);
            message.setTo(recipients.toArray(new String[0]));
            message.setSubject(String.format("EOD Error Report - %s (%d errors)", 
                    date.format(DateTimeFormatter.ISO_DATE), errorCount));
            message.setText(report);

            mailSender.send(message);
            log.info("EOD report email sent to {}", recipients);

        } catch (Exception e) {
            log.error("Failed to send EOD report email: {}", e.getMessage(), e);
            throw e;
        }
    }

    // Manual trigger method (for testing)
    public void triggerReport() {
        List<String> recipients = parseRecipients();
        if (recipients.isEmpty()) {
            throw new IllegalStateException("No email recipients configured");
        }
        generateAndSendReport();
    }
}
