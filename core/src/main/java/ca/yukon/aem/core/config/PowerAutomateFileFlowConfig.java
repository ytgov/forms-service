package ca.yukon.aem.core.config;

import org.osgi.service.metatype.annotations.AttributeDefinition;
import org.osgi.service.metatype.annotations.ObjectClassDefinition;

@ObjectClassDefinition(
        name = "Yukon - Power Automate File Flow",
        description = "The Power Automate flow that saves files from AEM workflows to SharePoint, "
                + "and where it saves them"
)
public @interface PowerAutomateFileFlowConfig {

    @AttributeDefinition(
            name = "Flow URL",
            description = "The HTTP POST URL of the flow's \"When an HTTP request is received\" trigger. "
                    + "It holds the flow's key, so set it from a Cloud Manager secret."
    )
    String flow_url() default "";

    @AttributeDefinition(
            name = "SharePoint site URL",
            description = "The site the flow saves to, e.g. https://contoso.sharepoint.com/sites/rap"
    )
    String site_url() default "";

    @AttributeDefinition(
            name = "Folder path",
            description = "The document library, and folder if any, in that site, e.g. /Shared Documents/RAP Decisions"
    )
    String folder_path() default "";

    @AttributeDefinition(
            name = "Timeout (ms)",
            description = "How long to wait to connect, and then for the flow to answer"
    )
    int timeout_ms() default 60_000;
}
