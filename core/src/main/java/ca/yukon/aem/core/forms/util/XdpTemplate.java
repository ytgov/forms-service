package ca.yukon.aem.core.forms.util;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Reads what the fillable PDF step needs to know about an XDP. */
public final class XdpTemplate {

    private XdpTemplate() {
    }

    /**
     * The name of the XDP's root subform (the first subform in {@code <template>}), which binds to the data
     * record. Null when the XDP has none or it has no name.
     *
     * @throws IllegalArgumentException when the XDP isn't valid XML
     */
    public static String rootSubformName(final byte[] xdp) {
        final Document doc = XmlSupport.parse(xdp);
        final NodeList templates = doc.getElementsByTagNameNS("*", "template");
        if (templates.getLength() == 0) {
            return null;
        }
        final Element subform = XmlSupport.child((Element) templates.item(0), "subform");
        if (subform == null) {
            return null;
        }
        final String name = subform.getAttribute("name");
        return name.isEmpty() ? null : name;
    }
}
