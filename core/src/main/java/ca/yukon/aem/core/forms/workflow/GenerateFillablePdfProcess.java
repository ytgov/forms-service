package ca.yukon.aem.core.forms.workflow;

import ca.yukon.aem.core.forms.util.AfDataExtractor;
import ca.yukon.aem.core.forms.util.FileNameTemplate;
import ca.yukon.aem.core.forms.util.XdpTemplate;
import com.adobe.aemfd.docmanager.Document;
import com.adobe.fd.forms.api.FormsService;
import com.adobe.fd.forms.api.FormsServiceException;
import com.adobe.fd.forms.api.PDFFormRenderOptions;
import com.adobe.fd.forms.api.RenderAtClient;
import com.adobe.granite.workflow.WorkflowException;
import com.adobe.granite.workflow.WorkflowSession;
import com.adobe.granite.workflow.exec.WorkItem;
import com.adobe.granite.workflow.exec.WorkflowData;
import com.adobe.granite.workflow.exec.WorkflowProcess;
import com.adobe.granite.workflow.metadata.MetaDataMap;
import com.day.cq.dam.api.Asset;
import com.day.cq.dam.api.Rendition;
import org.apache.jackrabbit.JcrConstants;
import org.apache.sling.api.resource.PersistenceException;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

/**
 * AEM Workflow Process Step: renders a fillable (interactive) PDF from an XDP template, prefilled with the
 * submitted form data (WEBPLAN-185).
 *
 * <p>AEM's Document of Record is always flat. This step merges the same submission into a form-specific XDP
 * with the Forms Service instead, so the result keeps its fields and can be filled and saved in Acrobat
 * Reader. Multiline fields only grow as the user types when the XDP is saved as a dynamic XML form with
 * "Expand to fit" fields in flowed subforms.</p>
 *
 * <h2>Inputs</h2>
 * <ul>
 *   <li>Workflow payload: the submission folder that the "Invoke an AEM workflow" submit action creates.
 *       The submitted data can be XML or JSON (forms with a form data model submit JSON); see
 *       {@link AfDataExtractor}.</li>
 *   <li>Process arguments: comma- or newline-separated {@code key=value} pairs:
 *     <ul>
 *       <li>{@code template} (required): the XDP in the repository, e.g.
 *           {@code /content/dam/formsanddocuments/documents-of-record/hpw/Decision_RAP_v5.xdp}. Fragments and
 *           images the XDP refers to are looked up in the same folder.</li>
 *       <li>{@code dataResource}: the submitted XML under the payload. Default: {@code data.xml}.</li>
 *       <li>{@code outputResource}: where the PDF is written under the payload. Default:
 *           {@code fillable.pdf}.</li>
 *       <li>{@code fileName}: the name to deliver the PDF under, as a {@link FileNameTemplate} pattern, e.g.
 *           {@code RAP-Decision-{rapNumber}-{date}.pdf}. Dates are in Yukon time. Default: the
 *           {@code outputResource} name.</li>
 *       <li>{@code renderAtClient}: {@code AUTO} (the XDP decides), {@code YES} or {@code NO}.
 *           Default: {@code AUTO}.</li>
 *       <li>{@code locale}: e.g. {@code en_CA}. Default: the XDP's locale.</li>
 *     </ul>
 *   </li>
 * </ul>
 *
 * <h2>Outputs</h2>
 * <ul>
 *   <li>The PDF at {@code <payload>/<outputResource>}, as an {@code nt:file}.</li>
 *   <li>Workflow metadata {@code fillablePdfPath}: that path, and {@code fillablePdfFileName}: the name to
 *       deliver it under, for the step that delivers it (see {@link SendFileToPowerAutomateProcess}).</li>
 * </ul>
 */
@Component(
        service = WorkflowProcess.class,
        property = {
                "process.label=Yukon - Generate Fillable PDF from XDP"
        }
)
public class GenerateFillablePdfProcess implements WorkflowProcess {

    private static final Logger LOG = LoggerFactory.getLogger(GenerateFillablePdfProcess.class);

    static final String META_FILLABLE_PDF_PATH = "fillablePdfPath";
    static final String META_FILLABLE_PDF_FILE_NAME = "fillablePdfFileName";

    /** File name dates are Yukon dates, whatever the server's time zone. */
    static final ZoneId YUKON = ZoneId.of("America/Whitehorse");

    private static final String PDF_MIME_TYPE = "application/pdf";
    private static final String CRX_SCHEME = "crx://";

    @Reference
    private FormsService formsService;

    private Clock clock = Clock.system(YUKON);

    @Override
    public void execute(final WorkItem workItem, final WorkflowSession workflowSession, final MetaDataMap args)
            throws WorkflowException {
        final StepArgs stepArgs = StepArgs.parse(args == null ? null : args.get("PROCESS_ARGS", "string"));
        if (stepArgs.template == null || stepArgs.template.isEmpty()) {
            throw new WorkflowException("The step needs a template=<path to the XDP> argument");
        }
        final WorkflowData wfData = workItem.getWorkflowData();
        final String payloadPath = String.valueOf(wfData.getPayload());
        LOG.info("GenerateFillablePdfProcess starting. payload={} args={}", payloadPath, stepArgs);

        final ResourceResolver resolver = workflowSession.adaptTo(ResourceResolver.class);
        if (resolver == null) {
            throw new WorkflowException("Cannot adapt WorkflowSession to ResourceResolver");
        }
        final Resource payload = resolver.getResource(payloadPath);
        if (payload == null) {
            throw new WorkflowException("Workflow payload not found at " + payloadPath);
        }
        final byte[] xdp = readTemplate(resolver.getResource(stepArgs.template));
        if (xdp == null) {
            throw new WorkflowException("XDP template not found at " + stepArgs.template);
        }
        String rootSubform = null;
        try {
            rootSubform = XdpTemplate.rootSubformName(xdp);
        } catch (IllegalArgumentException e) {
            LOG.warn("Couldn't read the root subform of {}: {}", stepArgs.template, e.getMessage());
        }

        final byte[] submitted = readFile(payload.getChild(stepArgs.dataResource));
        if (submitted == null) {
            throw new WorkflowException(
                    "Form data (" + stepArgs.dataResource + ") not found under " + payloadPath);
        }
        final String formData;
        try {
            formData = AfDataExtractor.extractFormData(new String(submitted, StandardCharsets.UTF_8), rootSubform);
        } catch (IllegalArgumentException e) {
            throw new WorkflowException("Can't read the form data under " + payloadPath, e);
        }
        final String fileName;
        try {
            fileName = stepArgs.fileName == null
                    ? stepArgs.outputResource
                    : FileNameTemplate.expand(stepArgs.fileName, formData, clock);
        } catch (IllegalArgumentException e) {
            throw new WorkflowException("Can't name the PDF for " + payloadPath + ": " + e.getMessage(), e);
        }

        final byte[] pdf = render(stepArgs, xdp, formData);
        final String outputPath = writePdf(resolver, payload, stepArgs.outputResource, pdf);
        wfData.getMetaDataMap().put(META_FILLABLE_PDF_PATH, outputPath);
        wfData.getMetaDataMap().put(META_FILLABLE_PDF_FILE_NAME, fileName);
        LOG.info("Wrote fillable PDF ({} bytes) to {} as {}", pdf.length, outputPath, fileName);
    }

    /**
     * Renders from the XDP's bytes rather than by name: the Forms Service fails to open a template by name
     * from the workflow's thread ("AEM_FRM_001_004 … "r" is null"). The content root still lets fragments and
     * images the XDP refers to load from its folder.
     */
    private byte[] render(final StepArgs stepArgs, final byte[] xdp, final String formData)
            throws WorkflowException {
        final int slash = stepArgs.template.lastIndexOf('/');
        final PDFFormRenderOptions options = new PDFFormRenderOptions();
        options.setContentRoot(CRX_SCHEME + stepArgs.template.substring(0, slash));
        options.setRenderAtClient(stepArgs.renderAtClient);
        if (stepArgs.locale != null) {
            options.setLocale(stepArgs.locale);
        }
        try (Document template = new Document(xdp);
             Document data = new Document(formData.getBytes(StandardCharsets.UTF_8));
             Document pdf = formsService.renderPDFForm(template, data, options);
             InputStream in = pdf.getInputStream()) {
            return toBytes(in);
        } catch (FormsServiceException | IOException e) {
            throw new WorkflowException("The Forms Service couldn't render " + stepArgs.template, e);
        }
    }

    private static String writePdf(final ResourceResolver resolver, final Resource payload, final String name,
                                   final byte[] pdf) throws WorkflowException {
        try {
            final Resource existing = payload.getChild(name);
            if (existing != null) {
                resolver.delete(existing);
            }
            final Map<String, Object> fileProps = new HashMap<>();
            fileProps.put(JcrConstants.JCR_PRIMARYTYPE, JcrConstants.NT_FILE);
            final Resource file = resolver.create(payload, name, fileProps);

            final Map<String, Object> contentProps = new HashMap<>();
            contentProps.put(JcrConstants.JCR_PRIMARYTYPE, JcrConstants.NT_RESOURCE);
            contentProps.put(JcrConstants.JCR_MIMETYPE, PDF_MIME_TYPE);
            contentProps.put(JcrConstants.JCR_LASTMODIFIED, Calendar.getInstance());
            contentProps.put(JcrConstants.JCR_DATA, new java.io.ByteArrayInputStream(pdf));
            resolver.create(file, JcrConstants.JCR_CONTENT, contentProps);
            resolver.commit();
            return file.getPath();
        } catch (PersistenceException e) {
            resolver.revert();
            throw new WorkflowException("Couldn't save the PDF under " + payload.getPath(), e);
        }
    }

    /** The XDP's bytes, whether it's a DAM asset (as in /content/dam/formsanddocuments) or a file. */
    private static byte[] readTemplate(final Resource resource) {
        if (resource == null) {
            return null;
        }
        final Asset asset = resource.adaptTo(Asset.class);
        final Rendition original = asset == null ? null : asset.getOriginal();
        if (original != null) {
            try (InputStream in = original.getStream()) {
                return in == null ? null : toBytes(in);
            } catch (IOException e) {
                LOG.warn("Failed to read {}: {}", resource.getPath(), e.getMessage());
                return null;
            }
        }
        return readFile(resource);
    }

    /** The file's bytes, whether {@code resource} is an {@code nt:file} or its {@code jcr:content}. */
    private static byte[] readFile(final Resource resource) {
        if (resource == null) {
            return null;
        }
        InputStream in = resource.adaptTo(InputStream.class);
        if (in == null) {
            final Resource content = resource.getChild(JcrConstants.JCR_CONTENT);
            in = content == null ? null : content.adaptTo(InputStream.class);
        }
        if (in == null) {
            return null;
        }
        try (InputStream stream = in) {
            return toBytes(stream);
        } catch (IOException e) {
            LOG.warn("Failed to read {}: {}", resource.getPath(), e.getMessage());
            return null;
        }
    }

    private static byte[] toBytes(final InputStream in) throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final byte[] buf = new byte[8192];
        int read;
        while ((read = in.read(buf)) != -1) {
            out.write(buf, 0, read);
        }
        return out.toByteArray();
    }

    // ------------------------------------------------------------------
    // Process step arguments
    // ------------------------------------------------------------------

    static class StepArgs {
        String template;
        String dataResource = "data.xml";
        String outputResource = "fillable.pdf";
        String fileName;
        RenderAtClient renderAtClient = RenderAtClient.AUTO;
        String locale;

        static StepArgs parse(final String raw) {
            final StepArgs out = new StepArgs();
            if (raw == null || raw.trim().isEmpty()) {
                return out;
            }
            for (String pair : raw.split("[,\\n]")) {
                final int eq = pair.indexOf('=');
                if (eq < 0) {
                    continue;
                }
                final String key = pair.substring(0, eq).trim();
                final String val = pair.substring(eq + 1).trim();
                if (val.isEmpty()) {
                    continue;
                }
                switch (key) {
                    case "template":       out.template = val; break;
                    case "dataResource":   out.dataResource = val; break;
                    case "outputResource": out.outputResource = val; break;
                    case "fileName":       out.fileName = val; break;
                    case "renderAtClient": out.renderAtClient = RenderAtClient.valueOf(val.toUpperCase()); break;
                    case "locale":         out.locale = val; break;
                    default:               /* ignore unknown */ break;
                }
            }
            return out;
        }

        @Override
        public String toString() {
            return "template=" + template + ", dataResource=" + dataResource + ", outputResource="
                    + outputResource + ", fileName=" + fileName + ", renderAtClient=" + renderAtClient + ", locale=" + locale;
        }
    }
}
