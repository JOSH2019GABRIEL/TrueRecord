package com.recordiq.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "recordiq.import")
public class ImportProperties {

    private int maxPreviewRows = 50;
    private List<String> supportedExtensions;
    private String storagePath = "./data/imports";

    public int getMaxPreviewRows() { return maxPreviewRows; }
    public void setMaxPreviewRows(int maxPreviewRows) { this.maxPreviewRows = maxPreviewRows; }
    public List<String> getSupportedExtensions() { return supportedExtensions; }
    public void setSupportedExtensions(List<String> supportedExtensions) { this.supportedExtensions = supportedExtensions; }
    public String getStoragePath() { return storagePath; }
    public void setStoragePath(String storagePath) { this.storagePath = storagePath; }
}
