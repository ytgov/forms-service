package ca.yukon.aem.core.models;

import ca.yukon.aem.core.testcontext.AppAemContext;
import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(AemContextExtension.class)
class ValidationSummaryModelTest {

    private final AemContext context = AppAemContext.newAemContext();

    @Test
    void testTexts_notSet_returnEmpty() {
        // The script fills in the default in the page's language: AEM caches this HTML for every page.
        ValidationSummaryModel model = model();
        assertFalse(model.isShowBadge());
        assertEquals("", model.getBadgeText());
        assertEquals("", model.getTitleText());
        assertEquals("", model.getIntroText());
        assertEquals("", model.getIntroTextOne());
    }

    @Test
    void testTexts_blank_returnEmpty() {
        ValidationSummaryModel model = model("titleText", "   ", "introText", "");
        assertEquals("", model.getTitleText());
        assertEquals("", model.getIntroText());
    }

    @Test
    void testTexts_set_returnTrimmedText() {
        ValidationSummaryModel model = model(
            "titleText", " Il y a un problème ",
            "introText", "Corrigez ces {count} erreurs avant de soumettre.",
            "introTextOne", "Corrigez cette erreur avant de soumettre.",
            "badgeText", "Nouveau : résumé des erreurs");
        assertEquals("Il y a un problème", model.getTitleText());
        assertEquals("Corrigez ces {count} erreurs avant de soumettre.", model.getIntroText());
        assertEquals("Corrigez cette erreur avant de soumettre.", model.getIntroTextOne());
        assertEquals("Nouveau : résumé des erreurs", model.getBadgeText());
    }

    @Test
    void testShowBadge_true_showsBadge() {
        assertTrue(model("showBadge", true).isShowBadge());
    }

    @Test
    void testShowBadge_false_hidesBadge() {
        assertFalse(model("showBadge", false).isShowBadge());
    }

    private static final String FORM_CONTENT = "/content/forms/af/test-form/jcr:content";

    private ValidationSummaryModel model(Object... properties) {
        if (context.resourceResolver().getResource(FORM_CONTENT) == null) {
            context.create().resource(FORM_CONTENT);
        }
        context.currentResource(context.create().resource(
            FORM_CONTENT + "/guideContainer/validationsummary", properties));
        return context.request().adaptTo(ValidationSummaryModel.class);
    }
}
