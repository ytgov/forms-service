package ca.yukon.aem.core.forms.util;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AfDataExtractorTest {

    private static final String PARSER = "javax.xml.parsers.DocumentBuilderFactory";
    private static final String TRANSFORMER = "javax.xml.transform.TransformerFactory";
    private static String previousParser;
    private static String previousTransformer;

    @BeforeAll
    static void forceJdkXmlParser() {
        // The AEM SDK test classpath includes an old Xerces that does not implement
        // setFeature(). Force JAXP to use the JDK's built-in implementations instead.
        previousParser = System.getProperty(PARSER);
        previousTransformer = System.getProperty(TRANSFORMER);
        System.setProperty(PARSER, "com.sun.org.apache.xerces.internal.jaxp.DocumentBuilderFactoryImpl");
        System.setProperty(TRANSFORMER, "com.sun.org.apache.xalan.internal.xsltc.trax.TransformerFactoryImpl");
    }

    @AfterAll
    static void restoreXmlFactories() {
        // Other tests share this JVM and expect the classpath's factories (the JDK transformer, for one,
        // adds standalone="no" to the XML declaration).
        restore(PARSER, previousParser);
        restore(TRANSFORMER, previousTransformer);
    }

    private static void restore(final String key, final String value) {
        if (value == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, value);
        }
    }

    @Test
    void xfaFormRootIsUnwrapped() {
        String xml = "<afData><afUnboundData><data><form1><dmReasons>Line 1\nLine 2</dmReasons></form1></data>"
                + "</afUnboundData><afBoundData><data xmlns:xfa=\"http://www.xfa.org/schema/xfa-data/1.0/\"/>"
                + "</afBoundData><afSubmissionInfo><stateOverrides/></afSubmissionInfo></afData>";
        assertEquals("<form1><dmReasons>Line 1\nLine 2</dmReasons></form1>",
                AfDataExtractor.extractFormData(xml, "form1"));
    }

    @Test
    void dataIsTheRecordWhenTheXdpRootIsData() {
        // Decision_RAP_v4.xdp: root subform "data", fields bound to $record.x and $.RAPDecisions.y
        String xml = "<afData><afBoundData><data><rapNumber>R-1</rapNumber>"
                + "<RAPDecisions><advisorName>A</advisorName></RAPDecisions></data></afBoundData></afData>";
        assertEquals("<data><rapNumber>R-1</rapNumber><RAPDecisions><advisorName>A</advisorName></RAPDecisions></data>",
                AfDataExtractor.extractFormData(xml, "data"));
    }

    @Test
    void aSingleTopLevelFieldIsKeptWhenTheXdpRootIsData() {
        String xml = "<afData><afBoundData><data><RAPDecisions><advisorName>A</advisorName></RAPDecisions></data>"
                + "</afBoundData></afData>";
        assertEquals("<data><RAPDecisions><advisorName>A</advisorName></RAPDecisions></data>",
                AfDataExtractor.extractFormData(xml, "data"));
    }

    @Test
    void boundDataWinsOverUnboundData() {
        String xml = "<afData><afUnboundData><data><extra>x</extra></data></afUnboundData>"
                + "<afBoundData><data><rap><name>A</name></rap></data></afBoundData></afData>";
        assertEquals("<rap><name>A</name></rap>", AfDataExtractor.extractFormData(xml, null));
    }

    @Test
    void unwrappedXmlIsReturnedUnchanged() {
        String xml = "<?xml version=\"1.0\"?><form1><name>A</name></form1>";
        assertEquals(xml, AfDataExtractor.extractFormData(xml, "form1"));
    }

    @Test
    void wrapperWithoutFormDataFails() {
        String xml = "<afData><afUnboundData><data/></afUnboundData><afBoundData><data/></afBoundData></afData>";
        assertThrows(IllegalArgumentException.class, () -> AfDataExtractor.extractFormData(xml, "data"));
    }

    @Test
    void doctypeIsRefused() {
        String xml = "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><x>&e;</x>";
        assertThrows(IllegalArgumentException.class, () -> AfDataExtractor.extractFormData(xml, null));
    }

    @Test
    void jsonBecomesXmlShapedLikeTheSampleData() {
        String json = "{\"afData\":{\"afUnboundData\":{\"data\":{}},\"afBoundData\":{\"data\":{"
                + "\"rapNumber\":\"TEST-0001\",\"TotalEstimatedCost\":50000,\"excludeFromDoR\":null,"
                + "\"RAPSubmissions\":{\"justifications\":[{\"Explanation\":\"First\\nline 2\",\"justificationID\":1},"
                + "{\"Explanation\":\"Second & <more>\",\"justificationID\":2}]},"
                + "\"RAPDecisions\":{\"recommendedByPSC\":\"Yes\",\"advisorName\":\"Test Advisor\"},"
                + "\"bad name\":\"skipped\"}},"
                + "\"afSubmissionInfo\":{\"lastFocusItem\":\"x\"}}}";
        assertEquals("<data><rapNumber>TEST-0001</rapNumber><TotalEstimatedCost>50000</TotalEstimatedCost>"
                        + "<excludeFromDoR/>"
                        + "<RAPSubmissions><justifications><Explanation>First\nline 2</Explanation>"
                        + "<justificationID>1</justificationID></justifications>"
                        + "<justifications><Explanation>Second &amp; &lt;more&gt;</Explanation>"
                        + "<justificationID>2</justificationID></justifications></RAPSubmissions>"
                        + "<RAPDecisions><recommendedByPSC>Yes</recommendedByPSC>"
                        + "<advisorName>Test Advisor</advisorName></RAPDecisions></data>",
                AfDataExtractor.extractFormData(json, "data"));
    }

    @Test
    void unboundJsonIsUsedWhenBoundIsEmpty() {
        String json = "{\"afData\":{\"afBoundData\":{\"data\":{}},\"afUnboundData\":{\"data\":{\"a\":\"1\",\"b\":\"2\"}}}}";
        assertEquals("<data><a>1</a><b>2</b></data>", AfDataExtractor.extractFormData(json, "data"));
    }

    @Test
    void unwrappedJsonIsConverted() {
        assertEquals("<data><a>1</a><b>x</b></data>",
                AfDataExtractor.extractFormData("{\"a\":1,\"b\":\"x\"}", "data"));
    }

    @Test
    void jsonWithoutFormDataFails() {
        assertThrows(IllegalArgumentException.class, () -> AfDataExtractor.extractFormData(
                "{\"afData\":{\"afBoundData\":{\"data\":{}},\"afUnboundData\":{\"data\":{}}}}", "data"));
    }

    @Test
    void invalidJsonFails() {
        assertThrows(IllegalArgumentException.class, () -> AfDataExtractor.extractFormData("{\"a\":", "data"));
    }
}
