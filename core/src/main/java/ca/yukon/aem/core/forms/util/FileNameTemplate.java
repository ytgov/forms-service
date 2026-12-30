package ca.yukon.aem.core.forms.util;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds a file name from a pattern such as {@code RAP-Decision-{rapNumber}-{date}.pdf}.
 *
 * <ul>
 *   <li>{@code {date}} is today's date as {@code yyyy-MM-dd} in the clock's time zone;
 *       {@code {date:yyyyMMdd}} uses that format instead.</li>
 *   <li>Any other {@code {name}} is the text of the first element called {@code name} in the form data,
 *       at any depth.</li>
 * </ul>
 *
 * <p>Characters SharePoint doesn't allow in file names ({@code " * : < > ? / \ |}, control characters) are
 * replaced with {@code -} in the values, and the result is trimmed.</p>
 */
public final class FileNameTemplate {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^{}:]+)(?::([^{}]+))?}");
    private static final Pattern NOT_ALLOWED = Pattern.compile("[\"*:<>?/\\\\|\\p{Cntrl}]");
    private static final String DATE = "date";

    private FileNameTemplate() {
    }

    /**
     * @param pattern  the file name pattern
     * @param formData the form data XML, as {@link AfDataExtractor#extractFormData} returns it
     * @param clock    gives today's date
     * @throws IllegalArgumentException when a field the pattern names is missing or empty, or a date format
     *                                  isn't valid
     */
    public static String expand(final String pattern, final String formData, final Clock clock) {
        final Matcher m = PLACEHOLDER.matcher(pattern);
        final StringBuffer out = new StringBuffer();
        Document doc = null;
        while (m.find()) {
            final String name = m.group(1).trim();
            final String value;
            if (DATE.equals(name)) {
                final String format = m.group(2) == null ? "yyyy-MM-dd" : m.group(2);
                value = LocalDate.now(clock).format(DateTimeFormatter.ofPattern(format));
            } else {
                if (doc == null) {
                    doc = XmlSupport.parse(formData);
                }
                value = fieldValue(doc, name);
            }
            m.appendReplacement(out, Matcher.quoteReplacement(clean(value)));
        }
        m.appendTail(out);
        final String fileName = out.toString().trim();
        if (fileName.isEmpty()) {
            throw new IllegalArgumentException("The file name pattern gives an empty name: " + pattern);
        }
        return fileName;
    }

    private static String fieldValue(final Document doc, final String name) {
        final NodeList found = doc.getElementsByTagNameNS("*", name);
        final String value = found.getLength() == 0 ? null : found.item(0).getTextContent();
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("The form data has no value for {" + name + "}");
        }
        return value.trim();
    }

    private static String clean(final String value) {
        return NOT_ALLOWED.matcher(value).replaceAll("-").trim();
    }
}
