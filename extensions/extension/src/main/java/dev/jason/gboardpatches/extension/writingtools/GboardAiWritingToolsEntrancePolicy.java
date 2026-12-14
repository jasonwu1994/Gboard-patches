package dev.jason.gboardpatches.extension.writingtools;

/**
 * Keeps the Writing Tools toolbar entrance reachable with the Gboard server backend.
 *
 * <p>The toolbar entrance module needs {@code HandlerEverProvisionedTag}, which follows the
 * provisioned tag of the current GenAI handler. The handler-type reader returns 1 when no handler
 * has started. Gboard maps that type to no tag at all and only falls back to the proofread handler
 * (type 2) while {@code writing_tools} is false. The server backend never starts a handler, so
 * with {@code writing_tools} forced on the entrance could never appear. Only that exact
 * combination is mapped back to the proofread handler type; any started handler is kept.
 */
public final class GboardAiWritingToolsEntrancePolicy {
    public static final int HANDLER_TYPE_NONE = 1;
    public static final int HANDLER_TYPE_PROOFREAD = 2;
    public static final String BACKEND_GBOARD_SERVER = "GBOARD_SERVER";

    private GboardAiWritingToolsEntrancePolicy() {
    }

    public static int entranceHandlerType(int stockType, boolean featureEnabled,
            String backendType) {
        if (stockType != HANDLER_TYPE_NONE || !featureEnabled) {
            return stockType;
        }
        return BACKEND_GBOARD_SERVER.equals(backendType) ? HANDLER_TYPE_PROOFREAD : stockType;
    }
}
