package ca.yukon.aem.core.forms.util;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringReader;
import java.io.StringWriter;

/**
 * Takes the form's own data out of an adaptive form submission, so an XDP can be merged with it.
 *
 * <p>An adaptive form submits its data wrapped as
 * {@code <afData><afUnboundData><data>…</data></afUnboundData><afBoundData><data>…</data></afBoundData></afData>}.
 * An XDP binds to the form's root element (e.g. {@code <form1>}), so the wrapper has to go. The bound data
 * (form with a schema or form data model) is used when it holds an element, otherwise the unbound data.
 * Anything that isn't wrapped in {@code afData} is returned unchanged.</p>
 */
public final class AfDataExtractor {

    static final String AF_DATA = "afData";
    static final String AF_BOUND_DATA = "afBoundData";
    static final String AF_UNBOUND_DATA = "afUnboundData";
    static final String DATA = "data";

    private AfDataExtractor() {
    }

    /**
     * Returns the XML an XDP binds to: the first element inside {@code afBoundData/data}, or else inside
     * {@code afUnboundData/data}. Returns {@code xml} unchanged when its root isn't {@code afData}.
     *
     * @throws IllegalArgumentException when the XML can't be parsed, or it's wrapped but holds no form data
     */
    public static String extractFormData(final String xml) {
        final Document doc = parse(xml);
        final Element root = doc.getDocumentElement();
        if (!AF_DATA.equals(localName(root))) {
            return xml;
        }
        Element formRoot = firstElement(child(child(root, AF_BOUND_DATA), DATA));
        if (formRoot == null) {
            formRoot = firstElement(child(child(root, AF_UNBOUND_DATA), DATA));
        }
        if (formRoot == null) {
            throw new IllegalArgumentException("The submitted afData holds no form data");
        }
        return serialize(formRoot);
    }

    private static Document parse(final String xml) {
        try {
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            final DocumentBuilder builder = factory.newDocumentBuilder();
            return builder.parse(new InputSource(new StringReader(xml)));
        } catch (Exception e) {
            throw new IllegalArgumentException("The submitted data isn't valid XML", e);
        }
    }

    private static String serialize(final Element element) {
        try {
            final TransformerFactory factory = TransformerFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            final Transformer transformer = factory.newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            final StringWriter out = new StringWriter();
            transformer.transform(new DOMSource(element), new StreamResult(out));
            return out.toString();
        } catch (Exception e) {
            throw new IllegalArgumentException("Couldn't write the form data", e);
        }
    }

    private static Element child(final Element parent, final String name) {
        if (parent == null) {
            return null;
        }
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n.getNodeType() == Node.ELEMENT_NODE && name.equals(localName(n))) {
                return (Element) n;
            }
        }
        return null;
    }

    private static Element firstElement(final Element parent) {
        if (parent == null) {
            return null;
        }
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                return (Element) n;
            }
        }
        return null;
    }

    private static String localName(final Node node) {
        return node.getLocalName() != null ? node.getLocalName() : node.getNodeName();
    }
}
