package ca.yukon.aem.core.models;

import ca.yukon.aem.core.utils.FormLanguage;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.models.annotations.Model;
import org.apache.sling.models.annotations.injectorspecific.Self;

/**
 * The language a form is shown in, for HTL: "fr" or "en". Same rules as the custom file upload and the
 * validation summary (see {@link FormLanguage}): the page the form is embedded in, not the form's own
 * {@code jcr:language}.
 */
@Model(adaptables = SlingHttpServletRequest.class)
public class FormLanguageModel {

    @Self
    private SlingHttpServletRequest request;

    public String getLanguage() {
        return FormLanguage.isFrench(request) ? "fr" : "en";
    }
}
