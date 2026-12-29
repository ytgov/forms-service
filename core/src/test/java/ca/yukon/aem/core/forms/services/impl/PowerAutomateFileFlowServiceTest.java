package ca.yukon.aem.core.forms.services.impl;

import ca.yukon.aem.core.config.PowerAutomateFileFlowConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PowerAutomateFileFlowServiceTest {

    private static PowerAutomateFileFlowConfig config(String url, String site, String folder) {
        PowerAutomateFileFlowConfig cfg = mock(PowerAutomateFileFlowConfig.class);
        when(cfg.flow_url()).thenReturn(url);
        when(cfg.site_url()).thenReturn(site);
        when(cfg.folder_path()).thenReturn(folder);
        when(cfg.timeout_ms()).thenReturn(1000);
        return cfg;
    }

    @Test
    void requestBody() {
        PowerAutomateFileFlowConfig cfg =
                config("https://flow", "https://x.sharepoint.com/sites/rap", "/Shared Documents/RAP");
        byte[] pdf = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII);
        JsonObject json = JsonParser.parseString(PowerAutomateFileFlowService.requestBody(
                cfg, "RAP-Decision-R1-2026-12-29.pdf", pdf, "application/pdf", "/content/forms/x")).getAsJsonObject();
        assertEquals("https://x.sharepoint.com/sites/rap", json.get("siteUrl").getAsString());
        assertEquals("/Shared Documents/RAP", json.get("folderPath").getAsString());
        assertEquals("RAP-Decision-R1-2026-12-29.pdf", json.get("fileName").getAsString());
        assertEquals("application/pdf", json.get("contentType").getAsString());
        assertEquals("%PDF-1.7", new String(Base64.getDecoder().decode(json.get("fileContent").getAsString()),
                StandardCharsets.US_ASCII));
        assertEquals("/content/forms/x", json.get("source").getAsString());
    }

    @Test
    void notConfiguredFails() {
        PowerAutomateFileFlowService service = new PowerAutomateFileFlowService();
        service.activate(config("", "https://x", "/y"));
        assertThrows(IOException.class, () -> service.sendFile("a.pdf", new byte[1], "application/pdf", "/p"));
        service.activate(config("https://flow", " ", "/y"));
        assertThrows(IOException.class, () -> service.sendFile("a.pdf", new byte[1], "application/pdf", "/p"));
    }
}
