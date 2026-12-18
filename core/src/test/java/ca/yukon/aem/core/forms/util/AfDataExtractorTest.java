package ca.yukon.aem.core.forms.util;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AfDataExtractorTest {

    @BeforeAll
    static void forceJdkXmlParser() {
        // The AEM SDK test classpath includes an old Xerces that does not implement
        // setFeature(). Force JAXP to use the JDK's built-in implementations instead.
        System.setProperty("javax.xml.parsers.DocumentBuilderFactory",
                "com.sun.org.apache.xerces.internal.jaxp.DocumentBuilderFactoryImpl");
        System.setProperty("javax.xml.transform.TransformerFactory",
                "com.sun.org.apache.xalan.internal.xsltc.trax.TransformerFactoryImpl");
    }

    @Test
    void unboundDataIsUnwrapped() {
        String xml = "<afData><afUnboundData><data><form1><dmReasons>Line 1\nLine 2</dmReasons></form1></data>"
                + "</afUnboundData><afBoundData><data xmlns:xfa=\"http://www.xfa.org/schema/xfa-data/1.0/\"/>"
                + "</afBoundData><afSubmissionInfo><stateOverrides/></afSubmissionInfo></afData>";
        assertEquals("<form1><dmReasons>Line 1\nLine 2</dmReasons></form1>",
                AfDataExtractor.extractFormData(xml));
    }

    @Test
    void boundDataWinsOverUnboundData() {
        String xml = "<afData><afUnboundData><data><extra>x</extra></data></afUnboundData>"
                + "<afBoundData><data><rap><name>A</name></rap></data></afBoundData></afData>";
        assertEquals("<rap><name>A</name></rap>", AfDataExtractor.extractFormData(xml));
    }

    @Test
    void unwrappedDataIsReturnedUnchanged() {
        String xml = "<?xml version=\"1.0\"?><form1><name>A</name></form1>";
        assertEquals(xml, AfDataExtractor.extractFormData(xml));
    }

    @Test
    void wrapperWithoutFormDataFails() {
        String xml = "<afData><afUnboundData><data/></afUnboundData><afBoundData><data/></afBoundData></afData>";
        assertThrows(IllegalArgumentException.class, () -> AfDataExtractor.extractFormData(xml));
    }

    @Test
    void doctypeIsRefused() {
        String xml = "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><x>&e;</x>";
        assertThrows(IllegalArgumentException.class, () -> AfDataExtractor.extractFormData(xml));
    }
}
