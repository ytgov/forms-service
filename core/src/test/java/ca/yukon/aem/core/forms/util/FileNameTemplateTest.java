package ca.yukon.aem.core.forms.util;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileNameTemplateTest {

    // 2026-12-30 04:30 UTC is still 2026-12-29 in Whitehorse (UTC-7).
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-30T04:30:00Z"), ZoneId.of("America/Whitehorse"));

    private static final String DATA = "<data><rapNumber> TEST-0001 </rapNumber>"
            + "<RAPDecisions><advisorName>A/B: \"C\"</advisorName></RAPDecisions><empty/></data>";

    @BeforeAll
    static void forceJdkXmlParser() {
        System.setProperty("javax.xml.parsers.DocumentBuilderFactory",
                "com.sun.org.apache.xerces.internal.jaxp.DocumentBuilderFactoryImpl");
    }

    @Test
    void rapDecisionName() {
        assertEquals("RAP-Decision-TEST-0001-2026-12-29.pdf",
                FileNameTemplate.expand("RAP-Decision-{rapNumber}-{date}.pdf", DATA, CLOCK));
    }

    @Test
    void nestedFieldsAndDateFormats() {
        assertEquals("A-B- -C- 20261229.pdf",
                FileNameTemplate.expand("{advisorName} {date:yyyyMMdd}.pdf", DATA, CLOCK));
    }

    @Test
    void noPlaceholders() {
        assertEquals("fillable.pdf", FileNameTemplate.expand("fillable.pdf", DATA, CLOCK));
    }

    @Test
    void missingOrEmptyFieldFails() {
        assertThrows(IllegalArgumentException.class,
                () -> FileNameTemplate.expand("RAP-{nope}.pdf", DATA, CLOCK));
        assertThrows(IllegalArgumentException.class,
                () -> FileNameTemplate.expand("RAP-{empty}.pdf", DATA, CLOCK));
    }
}
