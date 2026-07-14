package com.recordiq.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "recordiq.licensing")
public class LicensingProperties {

    private String publicKeyPath;
    private boolean enforceMachineFingerprint = false;
    private int gracePeriodDays = 7;

    public String getPublicKeyPath() { return publicKeyPath; }
    public void setPublicKeyPath(String publicKeyPath) { this.publicKeyPath = publicKeyPath; }
    public boolean isEnforceMachineFingerprint() { return enforceMachineFingerprint; }
    public void setEnforceMachineFingerprint(boolean enforceMachineFingerprint) { this.enforceMachineFingerprint = enforceMachineFingerprint; }
    public int getGracePeriodDays() { return gracePeriodDays; }
    public void setGracePeriodDays(int gracePeriodDays) { this.gracePeriodDays = gracePeriodDays; }
}
