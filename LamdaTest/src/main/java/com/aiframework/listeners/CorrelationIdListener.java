package com.aiframework.listeners;

import org.slf4j.MDC;
import org.testng.ITestListener;
import org.testng.ITestResult;

import java.util.UUID;

public class CorrelationIdListener implements ITestListener {

    private static final String CORRELATION_ID = "correlationId";

    @Override
    public void onTestStart(ITestResult result) {
        MDC.put(CORRELATION_ID, UUID.randomUUID().toString());
    }

    @Override
    public void onTestSuccess(ITestResult result) {
        MDC.remove(CORRELATION_ID);
    }

    @Override
    public void onTestFailure(ITestResult result) {
        MDC.remove(CORRELATION_ID);
    }

    @Override
    public void onTestSkipped(ITestResult result) {
        MDC.remove(CORRELATION_ID);
    }
}
