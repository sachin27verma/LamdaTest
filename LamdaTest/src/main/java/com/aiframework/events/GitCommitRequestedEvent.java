package com.aiframework.events;

import java.util.List;
import java.util.Map;

public class GitCommitRequestedEvent extends BaseFrameworkEvent {

    private final String branchName;
    private final String commitMessage;
    private final List<String> changedFiles;

    public GitCommitRequestedEvent(Object source, String correlationId, String moduleName,
                                    String testName, String branchName, String commitMessage,
                                    List<String> changedFiles, Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.branchName = branchName;
        this.commitMessage = commitMessage;
        this.changedFiles = changedFiles;
    }

    public String getBranchName() { return branchName; }
    public String getCommitMessage() { return commitMessage; }
    public List<String> getChangedFiles() { return changedFiles; }
}
