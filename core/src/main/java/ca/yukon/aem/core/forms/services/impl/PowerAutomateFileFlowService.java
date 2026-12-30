package ca.yukon.aem.core.forms.services.impl;

import ca.yukon.aem.core.config.PowerAutomateFileFlowConfig;
import com.google.gson.JsonObject;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Modified;
import org.osgi.service.metatype.annotations.Designate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Sends a file to the Power Automate flow that saves it in SharePoint.
 *
 * <p>The flow is triggered by "When an HTTP request is received". AEM POSTs this JSON:</p>
 * <pre>
 * {
 *   "siteUrl":     "https://contoso.sharepoint.com/sites/rap",   // from this service's config
 *   "folderPath":  "/Shared Documents/RAP Decisions",            // from this service's config
 *   "fileName":    "RAP-Decision-RAP-0042-2026-12-29.pdf",
 *   "contentType": "application/pdf",
 *   "fileContent": "JVBERi0xLjcK…",                               // base64
 *   "source":      "/content/forms/fp/…/submission"               // the AEM submission, for tracing
 * }
 * </pre>
 * <p>The flow should answer 2xx once the file is saved. Anything else, or no answer, fails the workflow step so
 * AEM retries it. The site and folder come from the config, so they can change per environment without
 * changing the flow.</p>
 */
@Component(service = PowerAutomateFileFlowService.class)
@Designate(ocd = PowerAutomateFileFlowConfig.class)
public class PowerAutomateFileFlowService {

    private static final Logger LOG = LoggerFactory.getLogger(PowerAutomateFileFlowService.class);

    private volatile PowerAutomateFileFlowConfig config;

    @Activate
    @Modified
    protected void activate(final PowerAutomateFileFlowConfig config) {
        this.config = config;
    }

    /**
     * POSTs the file to the flow.
     *
     * @throws IOException when the flow isn't configured, can't be reached, or doesn't answer 2xx
     */
    public void sendFile(final String fileName, final byte[] content, final String contentType,
                         final String source) throws IOException {
        final PowerAutomateFileFlowConfig cfg = config;
        if (cfg == null || isBlank(cfg.flow_url())) {
            throw new IOException("The Power Automate file flow has no URL configured");
        }
        if (isBlank(cfg.site_url()) || isBlank(cfg.folder_path())) {
            throw new IOException("The Power Automate file flow has no SharePoint site or folder configured");
        }
        final byte[] body = requestBody(cfg, fileName, content, contentType, source)
                .getBytes(StandardCharsets.UTF_8);

        final HttpURLConnection conn = (HttpURLConnection) new URL(cfg.flow_url()).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(cfg.timeout_ms());
            conn.setReadTimeout(cfg.timeout_ms());
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(body.length);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body);
            }
            final int status = conn.getResponseCode();
            if (status < 200 || status >= 300) {
                // Don't log the URL: it holds the flow's key.
                throw new IOException("The Power Automate file flow answered " + status + ": " + errorBody(conn));
            }
            LOG.info("Sent {} ({} bytes) to the Power Automate file flow, status {}",
                    fileName, content.length, status);
        } finally {
            conn.disconnect();
        }
    }

    static String requestBody(final PowerAutomateFileFlowConfig cfg, final String fileName, final byte[] content,
                              final String contentType, final String source) {
        final JsonObject json = new JsonObject();
        json.addProperty("siteUrl", cfg.site_url());
        json.addProperty("folderPath", cfg.folder_path());
        json.addProperty("fileName", fileName);
        json.addProperty("contentType", contentType);
        json.addProperty("fileContent", Base64.getEncoder().encodeToString(content));
        json.addProperty("source", source);
        return json.toString();
    }

    private static String errorBody(final HttpURLConnection conn) {
        try (InputStream in = conn.getErrorStream()) {
            if (in == null) {
                return "";
            }
            final byte[] bytes = new byte[2048];
            final int read = in.read(bytes);
            return read <= 0 ? "" : new String(bytes, 0, read, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private static boolean isBlank(final String s) {
        return s == null || s.trim().isEmpty();
    }
}
