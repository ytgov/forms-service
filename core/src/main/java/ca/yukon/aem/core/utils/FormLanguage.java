package ca.yukon.aem.core.utils;

import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ResourceUtil;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Whether a form is shown in French. The form's own {@code jcr:language} is ignored: authors can't easily set it,
 * so the language comes from the Sites page the form is embedded in. In order:
 * <ol>
 *     <li>the {@code afAcceptLang} parameter, e.g. {@code ?afAcceptLang=fr};</li>
 *     <li>a selector, e.g. {@code form.fr.html} (iframe embeds use {@code .iframe.fr.html});</li>
 *     <li>the page being viewed: the nearest {@code jcr:language} on it or its parents, else a {@code en} or
 *         {@code fr} folder in its path, e.g. {@code /content/yukon-forms/ca/fr/...};</li>
 *     <li>for requests sent to the form itself (submit, draft loading), the same for the page in the
 *         {@code Referer} header.</li>
 * </ol>
 * Anything else is English, including a form opened directly. Regional variants such as {@code fr-CA} count.
 *
 * <p>Use it only for requests that AEM doesn't cache, such as a submit. Don't use it to render a form: AEM caches
 * the form's HTML by form path and locale, not by the page it's embedded in, so the first page to render it would
 * decide the language for every page. Components choose their language in the browser from {@code <html lang>}.</p>
 */
public final class FormLanguage {

    public static final String LANGUAGE_PARAMETER = "afAcceptLang";
    static final String FRENCH = "fr";

    private static final String JCR_CONTENT = "jcr:content";
    private static final String JCR_LANGUAGE = "jcr:language";
    /** Forms and their Forms &amp; Documents entries; their language is ignored. */
    private static final String[] FORM_ROOTS = {"/content/forms/", "/content/dam/"};
    /** A language folder: {@code en}, {@code fr}, or with a region such as {@code fr_ca} or {@code fr-CA}. */
    private static final Pattern LANGUAGE_FOLDER = Pattern.compile("(?i)(en|fr)([-_][a-z]{2})?");

    private FormLanguage() {
    }

    public static boolean isFrench(SlingHttpServletRequest request) {
        if (request == null) {
            return false;
        }
        String parameter = request.getParameter(LANGUAGE_PARAMETER);
        if (StringUtils.isNotEmpty(parameter)) {
            return isFrenchCode(parameter);
        }
        for (String selector : request.getRequestPathInfo().getSelectors()) {
            if (isFrenchCode(selector)) {
                return true;
            }
        }
        ResourceResolver resolver = request.getResourceResolver();
        String language = pageLanguage(resolver, request, request.getRequestURI());
        if (language == null) {
            language = pageLanguage(resolver, request, refererPath(request.getHeader("Referer")));
        }
        return isFrenchCode(language);
    }

    /**
     * The language of the Sites page at {@code uri}, or {@code null} when there's no such page, it's a form, or it
     * has no language.
     */
    static String pageLanguage(ResourceResolver resolver, SlingHttpServletRequest request, String uri) {
        if (resolver == null || StringUtils.isBlank(uri)) {
            return null;
        }
        Resource resource = resolver.resolve(request, uri);
        if (resource == null || ResourceUtil.isNonExistingResource(resource)) {
            resource = resolver.getResource(withoutExtension(uri));
        }
        if (resource == null || isForm(resource.getPath())) {
            return null;
        }
        for (Resource current = resource; current != null; current = current.getParent()) {
            Resource content = JCR_CONTENT.equals(current.getName()) ? current : current.getChild(JCR_CONTENT);
            String language = content != null ? content.getValueMap().get(JCR_LANGUAGE, String.class) : null;
            if (StringUtils.isNotBlank(language)) {
                return language;
            }
        }
        return languageFolder(resource.getPath());
    }

    /** The deepest {@code en} or {@code fr} folder (e.g. {@code fr}, {@code fr_ca}) in {@code path}, or {@code null}. */
    static String languageFolder(String path) {
        String[] segments = StringUtils.split(path, '/');
        for (int i = segments.length - 1; i >= 0; i--) {
            if (LANGUAGE_FOLDER.matcher(segments[i]).matches()) {
                return segments[i];
            }
        }
        return null;
    }

    /** {@code /a/page.fr.html} -> {@code /a/page}. */
    private static String withoutExtension(String path) {
        int slash = path.lastIndexOf('/');
        int dot = path.indexOf('.', slash + 1);
        return dot > 0 ? path.substring(0, dot) : path;
    }

    private static boolean isForm(String path) {
        return StringUtils.startsWithAny(path, FORM_ROOTS);
    }

    /** The path of a Referer URL, or {@code null} when it isn't a valid URL. */
    static String refererPath(String referer) {
        if (StringUtils.isBlank(referer)) {
            return null;
        }
        try {
            return URI.create(referer.trim()).getPath();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static boolean isFrenchCode(String language) {
        return FRENCH.equals(languageOf(language));
    }

    /**
     * The language part of a code: {@code fr_CA} -> {@code fr}. The -1 limit keeps empty parts, so a code that is
     * only separators (e.g. {@code -}) gives an empty language instead of throwing.
     */
    private static String languageOf(String code) {
        return code == null ? null : code.split("[-_]", -1)[0].toLowerCase(Locale.ROOT);
    }
}
