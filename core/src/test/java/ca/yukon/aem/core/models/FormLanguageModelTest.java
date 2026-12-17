package ca.yukon.aem.core.models;

import ca.yukon.aem.core.testcontext.AppAemContext;
import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(AemContextExtension.class)
class FormLanguageModelTest {

    private final AemContext context = AppAemContext.newAemContext();

    @Test
    void frenchPage() {
        context.create().resource("/content/yukon-forms/ca/fr/apply/jcr:content", "jcr:language", "fr_ca");
        context.request().setPathInfo("/content/yukon-forms/ca/fr/apply.html");
        assertEquals("fr", model().getLanguage());
    }

    @Test
    void frenchFormOpenedDirectlyIsEnglish() {
        context.create().resource("/content/forms/af/yukon-forms/fr-form/jcr:content", "jcr:language", "fr");
        context.request().setPathInfo("/content/forms/af/yukon-forms/fr-form.html");
        assertEquals("en", model().getLanguage());
    }

    @Test
    void parameter() {
        context.request().setParameterMap(Collections.singletonMap("afAcceptLang", "fr"));
        assertEquals("fr", model().getLanguage());
    }

    private FormLanguageModel model() {
        context.addModelsForClasses(FormLanguageModel.class);
        return context.request().adaptTo(FormLanguageModel.class);
    }
}
