package ca.yukon.aem.core.forms.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.w3c.dom.DOMException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.Map;

/**
 * Takes the form's own data out of an adaptive form submission, as the XML an XDP can be merged with.
 *
 * <p>An adaptive form submits its data wrapped as
 * {@code <afData><afUnboundData><data>…</data></afUnboundData><afBoundData><data>…</data></afBoundData></afData>},
 * or as the same structure in JSON when the form uses a JSON schema or a form data model. The bound data is
 * used when it holds anything, otherwise the unbound data.</p>
 *
 * <p>JSON is turned into XML under a {@code <data>} root: an object becomes an element per property, an array
 * becomes one element per item, all named after the property, and {@code null} becomes an empty element. So
 * {@code {"a":{"b":[{"c":1},{"c":2}]}}} becomes {@code <data><a><b><c>1</c></b><b><c>2</c></b></a></data>}.</p>
 *
 * <p>Which element becomes the XDP's data record depends on the XDP. One generated from an adaptive form, such
 * as {@code Decision_RAP_v4.xdp}, has a root subform named {@code data} that binds to {@code <data>} itself. An
 * XFA form such as {@code form1} binds to the {@code <form1>} inside {@code <data>}. So {@code <data>} is
 * unwrapped only when its only child element has the root subform's name.</p>
 */
public final class AfDataExtractor {

    static final String AF_DATA = "afData";
    static final String AF_BOUND_DATA = "afBoundData";
    static final String AF_UNBOUND_DATA = "afUnboundData";
    static final String DATA = "data";

    private AfDataExtractor() {
    }

    /**
     * Returns the XML an XDP binds to.
     *
     * @param submitted       the submitted data, XML or JSON, wrapped in {@code afData} or not
     * @param rootSubformName the name of the XDP's root subform, or null when unknown. When null,
     *                        {@code <data>} is unwrapped when it holds exactly one element.
     * @throws IllegalArgumentException when the data can't be parsed, or it's wrapped but holds no form data
     */
    public static String extractFormData(final String submitted, final String rootSubformName) {
        if (submitted == null || submitted.trim().isEmpty()) {
            throw new IllegalArgumentException("The submitted data is empty");
        }
        final String trimmed = submitted.trim();
        if (trimmed.startsWith("{")) {
            return XmlSupport.serialize(record(fromJson(trimmed), rootSubformName));
        }
        final Document doc;
        try {
            doc = XmlSupport.parse(submitted);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("The submitted data isn't valid XML or JSON", e);
        }
        final Element root = doc.getDocumentElement();
        if (!AF_DATA.equals(XmlSupport.localName(root))) {
            return submitted;
        }
        Element data = XmlSupport.child(XmlSupport.child(root, AF_BOUND_DATA), DATA);
        if (!XmlSupport.hasChildElement(data)) {
            data = XmlSupport.child(XmlSupport.child(root, AF_UNBOUND_DATA), DATA);
        }
        if (!XmlSupport.hasChildElement(data)) {
            throw new IllegalArgumentException("The submitted afData holds no form data");
        }
        return XmlSupport.serialize(record(data, rootSubformName));
    }

    /** {@code <data>}, or the one element inside it when the XDP's root subform is named after that element. */
    private static Element record(final Element data, final String rootSubformName) {
        final Element only = XmlSupport.onlyChildElement(data);
        if (only == null) {
            return data;
        }
        if (rootSubformName == null) {
            return only;
        }
        return rootSubformName.equals(XmlSupport.localName(only)) ? only : data;
    }

    private static Element fromJson(final String json) {
        final JsonElement parsed;
        try {
            parsed = JsonParser.parseString(json);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("The submitted data isn't valid JSON", e);
        }
        if (!parsed.isJsonObject()) {
            throw new IllegalArgumentException("The submitted JSON isn't an object");
        }
        JsonObject formData = parsed.getAsJsonObject();
        final JsonObject afData = object(formData, AF_DATA);
        if (afData != null) {
            formData = object(object(afData, AF_BOUND_DATA), DATA);
            if (formData == null || formData.size() == 0) {
                formData = object(object(afData, AF_UNBOUND_DATA), DATA);
            }
            if (formData == null || formData.size() == 0) {
                throw new IllegalArgumentException("The submitted afData holds no form data");
            }
        }
        final Document doc = XmlSupport.newBuilder().newDocument();
        final Element root = doc.createElement(DATA);
        doc.appendChild(root);
        appendMembers(root, formData);
        return root;
    }

    private static JsonObject object(final JsonObject parent, final String name) {
        if (parent == null) {
            return null;
        }
        final JsonElement value = parent.get(name);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
    }

    private static void appendMembers(final Element parent, final JsonObject object) {
        for (Map.Entry<String, JsonElement> member : object.entrySet()) {
            append(parent, member.getKey(), member.getValue());
        }
    }

    private static void append(final Element parent, final String name, final JsonElement value) {
        if (value.isJsonArray()) {
            final JsonArray items = value.getAsJsonArray();
            for (JsonElement item : items) {
                append(parent, name, item);
            }
            return;
        }
        final Element element;
        try {
            element = parent.getOwnerDocument().createElement(name);
        } catch (DOMException e) {
            // Not a valid XML name, so no XDP field can bind to it.
            return;
        }
        parent.appendChild(element);
        if (value.isJsonObject()) {
            appendMembers(element, value.getAsJsonObject());
        } else if (value.isJsonPrimitive()) {
            element.setTextContent(value.getAsString());
        }
    }
}
