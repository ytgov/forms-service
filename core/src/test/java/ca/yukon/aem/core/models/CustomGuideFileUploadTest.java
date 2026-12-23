package ca.yukon.aem.core.models;

import ca.yukon.aem.core.testcontext.AppAemContext;
import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.wrappers.ValueMapDecorator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(AemContextExtension.class)
class CustomGuideFileUploadTest {

    private static final String FORM = "/content/forms/af/yukon-forms/test-form";
    private static final String FIELD = FORM + "/jcr:content/guideContainer/rootPanel/items/upload";

    private final AemContext context = AppAemContext.newAemContext();

    @BeforeEach
    void setUp() {
        context.create().resource(FORM + "/jcr:content", "jcr:title", "Test form");
        context.create().resource(FIELD);
    }

    @Test
    void blankMessagesAreLeftToTheWidget() {
        // The widget fills in the default in the page's language: AEM caches this HTML for every page.
        CustomGuideFileUpload field = field(Collections.singletonMap("msgTotal", "  "));
        assertEquals("", field.getMsgTotal());
        assertEquals("", field.getMsgFileTooLarge());
        assertEquals("", field.getMsgFileNameNotAllowed());
        assertEquals("", field.getMsgDuplicateFile());
        assertEquals("", field.getMsgTotalTooLarge());
    }

    @Test
    void authoredMessagesAreTrimmedAndKept() {
        Map<String, Object> props = new HashMap<>();
        props.put("msgFileTooLarge", " Too big: {fileName} ");
        props.put("fileNamePatternMessage", "Bad name: {fileName}");
        props.put("msgTotal", "Sum {total}");
        CustomGuideFileUpload field = field(props);
        assertEquals("Too big: {fileName}", field.getMsgFileTooLarge());
        assertEquals("Bad name: {fileName}", field.getMsgFileNameNotAllowed());
        assertEquals("Bad name: {fileName}", field.getFileNamePatternMessage());
        assertEquals("Sum {total}", field.getMsgTotal());
    }

    @Test
    void authoredTotalTooLargeAndDuplicateMessagesAreKept() {
        assertEquals("Too much: {maxTotal}",
                field(Collections.singletonMap("msgTotalTooLarge", "Too much: {maxTotal}")).getMsgTotalTooLarge());
        assertEquals("Already there: {fileName}",
                field(Collections.singletonMap("msgDuplicateFile", "Already there: {fileName}")).getMsgDuplicateFile());
    }

    @Test
    void maxTotalSizeIsAPositiveNumberOrBlank() {
        assertEquals("", field(Collections.emptyMap()).getMaxTotalSize());
        assertEquals("20", field(Collections.singletonMap("maxTotalSize", "20")).getMaxTotalSize());
        assertEquals("20", field(Collections.singletonMap("maxTotalSize", " 20.0 ")).getMaxTotalSize());
        assertEquals("12.5", field(Collections.singletonMap("maxTotalSize", 12.5d)).getMaxTotalSize());
        assertEquals("20", field(Collections.singletonMap("maxTotalSize", 20L)).getMaxTotalSize());
        assertEquals("", field(Collections.singletonMap("maxTotalSize", "")).getMaxTotalSize());
        assertEquals("", field(Collections.singletonMap("maxTotalSize", "0")).getMaxTotalSize());
        assertEquals("", field(Collections.singletonMap("maxTotalSize", "-5")).getMaxTotalSize());
        assertEquals("", field(Collections.singletonMap("maxTotalSize", "abc")).getMaxTotalSize());
    }

    private CustomGuideFileUpload field(Map<String, Object> props) {
        return field(context.resourceResolver().getResource(FIELD), props);
    }

    private CustomGuideFileUpload field(Resource fieldResource, Map<String, Object> props) {
        context.currentResource(fieldResource);
        return new CustomGuideFileUpload() {
            {
                resource = fieldResource;
                slingRequest = context.request();
                resourceProps = new ValueMapDecorator(new HashMap<>(props));
            }
        };
    }
}
