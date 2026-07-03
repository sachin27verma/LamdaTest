package com.aiframework.listeners;

import lombok.extern.slf4j.Slf4j;
import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestResult;

@Slf4j
public class HealingTestListener implements ITestListener {

    @Override
    public void onTestFailure(ITestResult result) {
        log.debug("Test failed: {} — healing listener notified", result.getName());
    }

    @Override
    public void onTestStart(ITestResult result) {
        log.debug("Test started: {}", result.getName());
    }

    @Override
    public void onTestSuccess(ITestResult result) {
        log.debug("Test passed: {}", result.getName());
    }

    @Override
    public void onStart(ITestContext context) {
        log.info("Suite started: {}", context.getName());
    }

    @Override
    public void onFinish(ITestContext context) {
        log.info("Suite finished: {} — passed={} failed={} skipped={}",
                context.getName(),
                context.getPassedTests().size(),
                context.getFailedTests().size(),
                context.getSkippedTests().size());
    }
}
