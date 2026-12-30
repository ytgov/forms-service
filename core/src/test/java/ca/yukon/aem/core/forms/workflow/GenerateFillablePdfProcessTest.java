package ca.yukon.aem.core.forms.workflow;

import com.adobe.fd.forms.api.RenderAtClient;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GenerateFillablePdfProcessTest {

    @Test
    void defaults() {
        GenerateFillablePdfProcess.StepArgs args = GenerateFillablePdfProcess.StepArgs.parse(null);
        assertNull(args.template);
        assertEquals("data.xml", args.dataResource);
        assertEquals("fillable.pdf", args.outputResource);
        assertEquals(RenderAtClient.AUTO, args.renderAtClient);
        assertNull(args.locale);
        assertNull(args.fileName);
    }

    @Test
    void argumentsAreRead() {
        GenerateFillablePdfProcess.StepArgs args = GenerateFillablePdfProcess.StepArgs.parse(
                "template=/content/dam/formsanddocuments/documents-of-record/hpw/Decision_RAP_v5.xdp,\n"
                        + "outputResource = rap-decision.pdf, renderAtClient=yes, locale=en_CA, other=x,\n"
                        + "fileName=RAP-Decision-{rapNumber}-{date}.pdf");
        assertEquals("/content/dam/formsanddocuments/documents-of-record/hpw/Decision_RAP_v5.xdp", args.template);
        assertEquals("data.xml", args.dataResource);
        assertEquals("rap-decision.pdf", args.outputResource);
        assertEquals(RenderAtClient.YES, args.renderAtClient);
        assertEquals("en_CA", args.locale);
        assertEquals("RAP-Decision-{rapNumber}-{date}.pdf", args.fileName);
    }

    @Test
    void emptyValuesKeepTheDefaults() {
        GenerateFillablePdfProcess.StepArgs args =
                GenerateFillablePdfProcess.StepArgs.parse("dataResource=, outputResource=");
        assertEquals("data.xml", args.dataResource);
        assertEquals("fillable.pdf", args.outputResource);
    }
}
