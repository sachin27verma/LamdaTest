package com.aiframework.events;

import java.util.List;
import java.util.Map;

public class HealingCompletedEvent extends BaseFrameworkEvent {

    private final boolean success;
    private final String healingType;
    private final List<String> changedFiles;
    private final String pullRequestUrl;

    public HealingCompletedEvent(Object source, String correlationId, String moduleName,
                                  String testName, boolean success, String healingType,
                                  List<String> changedFiles, String pullRequestUrl,
                                  Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.success = success;
        this.healingType = healingType;
        this.changedFiles = changedFiles;
        this.pullRequestUrl = pullRequestUrl;
    }

    public boolean isSuccess() { return success; }
    public String getHealingType() { return healingType; }
    public List<String> getChangedFiles() { return changedFiles; }
    public String getPullRequestUrl() { return pullRequestUrl; }
}
