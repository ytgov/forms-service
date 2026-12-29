package ca.yukon.aem.core.forms.util;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class XdpTemplateTest {

    @BeforeAll
    static void forceJdkXmlParser() {
        System.setProperty("javax.xml.parsers.DocumentBuilderFactory",
                "com.sun.org.apache.xerces.internal.jaxp.DocumentBuilderFactoryImpl");
    }

    @Test
    void rootSubformName() {
        String xdp = "<?xml version=\"1.0\"?><?xfa generator=\"x\"?><xdp:xdp xmlns:xdp=\"http://ns.adobe.com/xdp/\">"
                + "<template xmlns=\"http://www.xfa.org/schema/xfa-template/3.6/\">"
                + "<subform layout=\"tb\" locale=\"en_CA\" name=\"data\"><subform name=\"HeaderInfo\"/></subform>"
                + "</template></xdp:xdp>";
        assertEquals("data", XdpTemplate.rootSubformName(xdp.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void noTemplate() {
        assertNull(XdpTemplate.rootSubformName("<xdp/>".getBytes(StandardCharsets.UTF_8)));
    }
}
