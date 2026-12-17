package ca.yukon.aem.core.models;

import com.adobe.cq.export.json.ExporterConstants;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.models.annotations.DefaultInjectionStrategy;
import org.apache.sling.models.annotations.Exporter;
import org.apache.sling.models.annotations.Model;
import org.apache.sling.models.annotations.injectorspecific.ValueMapValue;

import javax.annotation.PostConstruct;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Model(
    adaptables = SlingHttpServletRequest.class,
    defaultInjectionStrategy = DefaultInjectionStrategy.OPTIONAL
)
@Exporter(name = ExporterConstants.SLING_MODEL_EXPORTER_NAME,
          extensions = ExporterConstants.SLING_MODEL_EXTENSION)
public class ValidationSummaryModel {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Field names (Somerset/API) to suppress from the validation summary. */
    @ValueMapValue
    private String[] excludedFields;

    /** Whether to show the badge above the summary. Off unless an author turns it on. */
    @ValueMapValue
    private Boolean showBadge;

    /** Badge text above the summary. */
    @ValueMapValue
    private String badgeText;

    /** Summary heading. */
    @ValueMapValue
    private String titleText;

    /** Line under the heading; "{count}" is replaced with the number of errors. */
    @ValueMapValue
    private String introText;

    /** Line under the heading when there is only one error. */
    @ValueMapValue
    private String introTextOne;

    private String excludedFieldsJson;

    @PostConstruct
    protected void init() {
        List<String> fields = (excludedFields != null)
            ? Arrays.asList(excludedFields)
            : Collections.emptyList();

        try {
            excludedFieldsJson = MAPPER.writeValueAsString(fields);
        } catch (JsonProcessingException e) {
            excludedFieldsJson = "[]";
        }
    }

    public String getExcludedFieldsJson() {
        return excludedFieldsJson;
    }

    public boolean isShowBadge() {
        return showBadge != null && showBadge;
    }

    public String getBadgeText() {
        return trimmed(badgeText);
    }

    public String getTitleText() {
        return trimmed(titleText);
    }

    public String getIntroText() {
        return trimmed(introText);
    }

    public String getIntroTextOne() {
        return trimmed(introTextOne);
    }

    /**
     * Authored text, trimmed, or "" when it's blank: the script then uses its default in the page's language.
     * It isn't chosen here because AEM caches the form's HTML without regard to the page it is embedded in.
     */
    private static String trimmed(String value) {
        return value == null ? "" : value.trim();
    }
}
