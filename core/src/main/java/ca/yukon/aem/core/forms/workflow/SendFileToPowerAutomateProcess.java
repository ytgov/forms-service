package ca.yukon.aem.core.forms.workflow;

import ca.yukon.aem.core.forms.services.impl.PowerAutomateFileFlowService;
import com.adobe.granite.workflow.WorkflowException;
import com.adobe.granite.workflow.WorkflowSession;
import com.adobe.granite.workflow.exec.WorkItem;
import com.adobe.granite.workflow.exec.WorkflowData;
import com.adobe.granite.workflow.exec.WorkflowProcess;
import com.adobe.granite.workflow.metadata.MetaDataMap;
import org.apache.jackrabbit.JcrConstants;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * AEM Workflow Process Step: sends the fillable PDF that {@link GenerateFillablePdfProcess} made to the Power
 * Automate flow that saves it in SharePoint (WEBPLAN-185). The flow and where it saves are set in the
 * "Yukon - Power Automate File Flow" OSGi config ({@link PowerAutomateFileFlowService}).
 *
 * <h2>Inputs</h2>
 * <ul>
 *   <li>Workflow metadata {@code fillablePdfPath} and {@code fillablePdfFileName}, from the step before.</li>
 *   <li>No process arguments.</li>
 * </ul>
 *
 * <p>If the flow can't be reached or doesn't answer 2xx, the step fails and AEM retries it.</p>
 */
@Component(
        service = WorkflowProcess.class,
        property = {
                "process.label=Yukon - Send File to Power Automate"
        }
)
public class SendFileToPowerAutomateProcess implements WorkflowProcess {

    private static final Logger LOG = LoggerFactory.getLogger(SendFileToPowerAutomateProcess.class);

    private static final String PDF_MIME_TYPE = "application/pdf";

    @Reference
    private PowerAutomateFileFlowService flow;

    @Override
    public void execute(final WorkItem workItem, final WorkflowSession workflowSession, final MetaDataMap args)
            throws WorkflowException {
        final WorkflowData wfData = workItem.getWorkflowData();
        final MetaDataMap meta = wfData.getMetaDataMap();
        final String path = meta.get(GenerateFillablePdfProcess.META_FILLABLE_PDF_PATH, String.class);
        final String fileName = meta.get(GenerateFillablePdfProcess.META_FILLABLE_PDF_FILE_NAME, String.class);
        if (path == null || fileName == null) {
            throw new WorkflowException("No fillable PDF to send: run \"Yukon - Generate Fillable PDF from XDP\" "
                    + "before this step");
        }
        final ResourceResolver resolver = workflowSession.adaptTo(ResourceResolver.class);
        if (resolver == null) {
            throw new WorkflowException("Cannot adapt WorkflowSession to ResourceResolver");
        }
        final byte[] pdf = read(resolver.getResource(path + "/" + JcrConstants.JCR_CONTENT));
        if (pdf == null) {
            throw new WorkflowException("The fillable PDF isn't at " + path);
        }
        try {
            flow.sendFile(fileName, pdf, PDF_MIME_TYPE, String.valueOf(wfData.getPayload()));
        } catch (IOException e) {
            throw new WorkflowException("Couldn't send " + fileName + " to Power Automate: " + e.getMessage(), e);
        }
        LOG.info("Sent {} from {} to Power Automate", fileName, path);
    }

    private static byte[] read(final Resource content) {
        final InputStream in = content == null ? null : content.adaptTo(InputStream.class);
        if (in == null) {
            return null;
        }
        try (InputStream stream = in) {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            final byte[] buf = new byte[8192];
            int read;
            while ((read = stream.read(buf)) != -1) {
                out.write(buf, 0, read);
            }
            return out.toByteArray();
        } catch (IOException e) {
            LOG.warn("Failed to read {}: {}", content.getPath(), e.getMessage());
            return null;
        }
    }
}
