package ca.yukon.aem.core.utils;

import ca.yukon.aem.core.testcontext.AppAemContext;
import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(AemContextExtension.class)
class FormLanguageTest {

    private static final String FR_FORM = "/content/forms/af/yukon-forms/fr-form";
    private static final String SITE = "/content/yukon-forms/ca";

    private final AemContext context = AppAemContext.newAemContext();

    @BeforeEach
    void setUp() {
        context.create().resource(FR_FORM + "/jcr:content", "jcr:language", "fr");
        context.create().resource(SITE + "/fr/jcr:content", "jcr:title", "Français");
        context.create().resource(SITE + "/fr/apply/jcr:content", "jcr:language", "fr_ca");
        context.create().resource(SITE + "/fr/no-language/jcr:content", "jcr:title", "Sans langue");
        context.create().resource(SITE + "/en/apply/jcr:content", "jcr:language", "en_ca");
        context.create().resource(SITE + "/en/french-page/jcr:content", "jcr:language", "fr");
    }

    @Test
    void formLanguageIsIgnored() {
        viewing(FR_FORM + "/jcr:content/guideContainer.html");
        assertFalse(FormLanguage.isFrench(context.request()));
    }

    @Test
    void pageLanguage() {
        viewing(SITE + "/fr/apply.html");
        assertTrue(FormLanguage.isFrench(context.request()));
        viewing(SITE + "/en/apply.html");
        assertFalse(FormLanguage.isFrench(context.request()));
    }

    @Test
    void pageLanguageWinsOverItsFolder() {
        viewing(SITE + "/en/french-page.html");
        assertTrue(FormLanguage.isFrench(context.request()));
    }

    @Test
    void languageFolderWhenNoPageHasALanguage() {
        viewing(SITE + "/fr/no-language.html");
        assertTrue(FormLanguage.isFrench(context.request()));
    }

    @Test
    void refererPageForRequestsToTheForm() {
        viewing(FR_FORM + "/jcr:content/guideContainer.af.submit.jsp");
        context.request().setHeader("Referer", "https://forms.yukon.ca" + SITE + "/fr/apply.html?dataRef=x");
        assertTrue(FormLanguage.isFrench(context.request()));
        context.request().setHeader("Referer", "https://forms.yukon.ca" + SITE + "/en/apply.html");
        assertFalse(FormLanguage.isFrench(context.request()));
    }

    @Test
    void refererThatIsAFormIsIgnored() {
        viewing(FR_FORM + "/jcr:content/guideContainer.af.submit.jsp");
        context.request().setHeader("Referer", "https://forms.yukon.ca" + FR_FORM + ".html");
        assertFalse(FormLanguage.isFrench(context.request()));
    }

    @Test
    void parameterAndSelectorWin() {
        viewing(SITE + "/fr/apply.html");
        context.request().setParameterMap(Collections.singletonMap("afAcceptLang", "en"));
        assertFalse(FormLanguage.isFrench(context.request()));

        viewing(SITE + "/en/apply.html");
        context.request().setParameterMap(Collections.singletonMap("afAcceptLang", "fr-CA"));
        assertTrue(FormLanguage.isFrench(context.request()));

        context.request().setParameterMap(Collections.emptyMap());
        context.requestPathInfo().setSelectorString("iframe.fr");
        assertTrue(FormLanguage.isFrench(context.request()));
    }

    @Test
    void separatorOnlyCodesAreNotFrench() {
        for (String code : new String[] {"-", "_", "--", "-_", "", "-fr"}) {
            assertFalse(FormLanguage.isFrenchCode(code), code);
        }
        viewing(SITE + "/fr/apply.html");
        context.request().setParameterMap(Collections.singletonMap("afAcceptLang", "-"));
        assertFalse(FormLanguage.isFrench(context.request()));
        context.request().setParameterMap(Collections.emptyMap());
        context.requestPathInfo().setSelectorString("-");
        assertTrue(FormLanguage.isFrench(context.request()));
    }

    @Test
    void helpers() {
        assertEquals("fr", FormLanguage.languageFolder("/content/yukon-forms/ca/fr/apply"));
        assertEquals("en_ca", FormLanguage.languageFolder("/content/site/en_ca/french-pages"));
        assertNull(FormLanguage.languageFolder("/content/yukon-forms/ca/en-route"));
        assertEquals("/content/a/b.html", FormLanguage.refererPath("https://host/content/a/b.html?x=1#y"));
        assertNull(FormLanguage.refererPath("not a url"));
        assertNull(FormLanguage.refererPath(null));
        assertTrue(FormLanguage.isFrenchCode("FR_ca"));
        assertFalse(FormLanguage.isFrenchCode("en"));
        assertFalse(FormLanguage.isFrench(null));
    }

    private void viewing(String uri) {
        context.request().setPathInfo(uri);
    }
}
