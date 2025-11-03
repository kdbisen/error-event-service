package com.example.errorevent.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Extracts OpenShift/Kubernetes cluster information at runtime from environment and files
 */
@Slf4j
@Component
@Data
public class ClusterInfo {

    private String clusterName;
    private String namespace;
    private String podName;
    private String nodeName;

    @PostConstruct
    public void init() {
        // Cluster name - from environment variables
        clusterName = getEnv("CLUSTER_NAME");
        if (isEmpty(clusterName)) {
            clusterName = getEnv("OPENSHIFT_CLUSTER_NAME");
        }

        // Namespace - try multiple sources
        namespace = getEnv("NAMESPACE");
        if (isEmpty(namespace)) {
            namespace = getEnv("OPENSHIFT_BUILD_NAMESPACE");
        }
        if (isEmpty(namespace)) {
            namespace = getEnv("KUBERNETES_NAMESPACE");
        }
        if (isEmpty(namespace)) {
            namespace = readFromFile("/var/run/secrets/kubernetes.io/serviceaccount/namespace");
        }

        // Pod name - from HOSTNAME (standard K8s env var set by platform)
        podName = getEnv("HOSTNAME");
        if (isEmpty(podName)) {
            podName = getEnv("POD_NAME");
        }
        if (isEmpty(podName)) {
            // Try from downward API file
            podName = readFromFile("/etc/podinfo/name");
        }

        // Node name - from downward API (if exposed)
        nodeName = getEnv("NODE_NAME");
        if (isEmpty(nodeName)) {
            nodeName = readFromFile("/etc/podinfo/nodeName");
        }

        // Log detected cluster info
        if (isRunningInCluster()) {
            log.info("Cluster info detected - Namespace: {}, Pod: {}, Cluster: {}, Node: {}", 
                    namespace, podName, clusterName, nodeName);
        } else {
            log.debug("Not running in cluster - cluster info not available");
        }
    }

    public boolean isRunningInCluster() {
        return !isEmpty(namespace) || !isEmpty(podName);
    }

    private String getEnv(String key) {
        String value = System.getenv(key);
        return isEmpty(value) ? null : value.trim();
    }

    private String readFromFile(String path) {
        try {
            File file = new File(path);
            if (file.exists() && file.canRead()) {
                String content = Files.readString(Paths.get(path)).trim();
                return isEmpty(content) ? null : content;
            }
        } catch (Exception e) {
            // Ignore - file not accessible (not running in cluster or no permissions)
            log.trace("Could not read cluster info from {}: {}", path, e.getMessage());
        }
        return null;
    }

    private boolean isEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }
}
