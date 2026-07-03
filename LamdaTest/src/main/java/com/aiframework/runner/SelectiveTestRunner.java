package com.aiframework.runner;

import com.aiframework.events.RerunCompletedEvent;
import com.aiframework.events.RerunRequestedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.testng.ITestResult;
import org.testng.TestNG;
import org.testng.xml.XmlClass;
import org.testng.xml.XmlSuite;
import org.testng.xml.XmlTest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class SelectiveTestRunner {

    private final ApplicationEventPublisher eventPublisher;
    private final ImpactAnalyser impactAnalyser;

    @Async
    @EventListener
    public void onRerunRequested(RerunRequestedEvent event) {
        log.info("[{}] SelectiveTestRunner — rerunning {} impacted test(s)",
                event.getCorrelationId(), event.getImpactedTests().size());

        List<String> testsToRun = event.getImpactedTests();
        if (testsToRun.isEmpty()) {
            log.warn("[{}] No impacted tests to rerun", event.getCorrelationId());
            return;
        }

        RunResult result = runTests(testsToRun);
        log.info("[{}] Rerun complete — passed={} failed={} total={}",
                event.getCorrelationId(), result.passed, result.failed, result.total);

        Map<String, Object> metadata = new HashMap<>(event.getMetadata());
        metadata.put("rerunTests", testsToRun);

        eventPublisher.publishEvent(new RerunCompletedEvent(
                this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                result.failed == 0, result.total, result.passed, result.failed, metadata));
    }

    public RunResult runTests(List<String> fullyQualifiedTestClasses) {
        AtomicInteger passed = new AtomicInteger(0);
        AtomicInteger failed = new AtomicInteger(0);

        TestNG testng = new TestNG();
        testng.setVerbose(0);
        testng.setUseDefaultListeners(false);

        XmlSuite suite = new XmlSuite();
        suite.setName("Selective Rerun Suite");
        suite.setParallel(XmlSuite.ParallelMode.NONE);

        XmlTest xmlTest = new XmlTest(suite);
        xmlTest.setName("Impacted Tests");

        List<XmlClass> xmlClasses = new ArrayList<>();
        for (String fqcn : fullyQualifiedTestClasses) {
            try {
                Class<?> clazz = Class.forName(fqcn);
                xmlClasses.add(new XmlClass(clazz));
                log.debug("Queued for rerun: {}", fqcn);
            } catch (ClassNotFoundException e) {
                log.warn("Test class not found — skipping: {}", fqcn);
            }
        }
        xmlTest.setXmlClasses(xmlClasses);
        testng.setXmlSuites(List.of(suite));

        testng.addListener(new org.testng.ITestListener() {
            @Override
            public void onTestSuccess(ITestResult result) { passed.incrementAndGet(); }
            @Override
            public void onTestFailure(ITestResult result) { failed.incrementAndGet(); }
        });

        testng.run();

        return new RunResult(passed.get() + failed.get(), passed.get(), failed.get());
    }

    public record RunResult(int total, int passed, int failed) {}
}
