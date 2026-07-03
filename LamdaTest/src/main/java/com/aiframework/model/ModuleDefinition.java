package com.aiframework.model;

import lombok.Data;

import java.util.List;

@Data
public class ModuleDefinition {

    private String module;
    private FrontendDefinition frontend;
    private BackendDefinition backend;

    @Data
    public static class FrontendDefinition {
        private String page;
        private List<String> fields;
        private List<String> actions;
    }

    @Data
    public static class BackendDefinition {
        private String endpoint;
        private String method;
        private List<String> payload;
        private List<String> responseFields;
        private String openApiUrl;
    }
}
