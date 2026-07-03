package com.aiframework.events;

import java.util.Map;

public class PullRequestRequestedEvent extends BaseFrameworkEvent {

    private final String branchName;
    private final String prTitle;
    private final String prDescription;
    private final String rootCause;
    private final String fixSummary;

    public PullRequestRequestedEvent(Object source, String correlationId, String moduleName,
                                      String testName, String branchName, String prTitle,
                                      String prDescription, String rootCause, String fixSummary,
                                      Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.branchName = branchName;
        this.prTitle = prTitle;
        this.prDescription = prDescription;
        this.rootCause = rootCause;
        this.fixSummary = fixSummary;
    }

    public String getBranchName() { return branchName; }
    public String getPrTitle() { return prTitle; }
    public String getPrDescription() { return prDescription; }
    public String getRootCause() { return rootCause; }
    public String getFixSummary() { return fixSummary; }
}
