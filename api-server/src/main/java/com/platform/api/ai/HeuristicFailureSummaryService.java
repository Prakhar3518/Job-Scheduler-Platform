package com.platform.api.ai;

import com.platform.common.entity.ExecutionLog;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Default FailureSummaryService — pattern-matches common exception
 * signatures in the stack trace / error message into short, human
 * explanations. This is deliberately simple and deterministic (no network
 * call, no API key required, works offline) so the platform is fully
 * functional out of the box; see FailureSummaryService's javadoc for how
 * a real LLM-backed implementation would replace this.
 *
 * Patterns are checked in order and the first match wins — ordered
 * roughly from most to least specific, so e.g. a timeout inside a
 * connection-refused scenario is reported as "connection refused" (the
 * more actionable root cause) rather than the more generic "timeout".
 */
@Service
public class HeuristicFailureSummaryService implements FailureSummaryService {

    private static final Map<String, String> PATTERNS = new LinkedHashMap<>();
    static {
        PATTERNS.put("connection refused", "The job couldn't reach a downstream service — it was likely down or unreachable at execution time.");
        PATTERNS.put("timed?\\s?out", "The job exceeded its allotted time. This may indicate a slow downstream dependency or a timeout configured too aggressively for this job type.");
        PATTERNS.put("nullpointerexception", "The job's handler encountered an unexpected null value — likely a malformed or incomplete payload.");
        PATTERNS.put("outofmemoryerror", "The worker ran out of memory while executing this job. Consider reducing batch/payload size or increasing worker heap.");
        PATTERNS.put("(constraint|duplicate)", "The job attempted a database write that violated a constraint — possibly a duplicate submission or a race with another job.");
        PATTERNS.put("(401|unauthorized|403|forbidden)", "The job failed authentication or authorization against an external service — credentials may be invalid or expired.");
        PATTERNS.put("(429|rate limit)", "The job was rate-limited by a downstream service. Consider lowering this queue's throughput or adding backoff.");
        PATTERNS.put("no jobhandler registered", "No handler is registered for this job's type — this is a deployment/configuration issue, not a transient failure. Retrying will not help until a handler is added.");
    }

    @Override
    public String summarize(ExecutionLog executionLog) {
        String haystack = ((executionLog.getErrorMessage() != null ? executionLog.getErrorMessage() : "") + " " +
                (executionLog.getStackTrace() != null ? executionLog.getStackTrace() : "")).toLowerCase();

        for (var entry : PATTERNS.entrySet()) {
            if (haystack.matches("(?s).*" + entry.getKey() + ".*")) {
                return entry.getValue();
            }
        }

        if (executionLog.getErrorMessage() != null && !executionLog.getErrorMessage().isBlank()) {
            return "Failed with: " + truncate(executionLog.getErrorMessage(), 200);
        }
        return "Job failed with no captured error message — check the full stack trace for details.";
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
