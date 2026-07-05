package com.platform.api.ai;

import com.platform.common.entity.ExecutionLog;

/**
 * Summarizes a job's failure into a short, human-readable explanation.
 * Defined as an interface rather than a concrete class because the default
 * implementation (HeuristicFailureSummaryService) is a pattern-matcher over
 * common exception signatures with no external dependencies — swapping in
 * an LLM-backed implementation later means implementing this interface and
 * registering it as the primary bean; every call site already depends on
 * the interface, not a concrete class, so nothing else changes.
 */
public interface FailureSummaryService {

    /**
     * @return a short (1-3 sentence), human-readable explanation of why
     * this execution likely failed, suitable for display in the DLQ
     * inspector without the operator needing to read a raw stack trace.
     */
    String summarize(ExecutionLog executionLog);
}
