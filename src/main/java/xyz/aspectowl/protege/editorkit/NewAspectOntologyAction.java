package xyz.aspectowl.protege.editorkit;

import org.protege.editor.core.ProtegeManager;
import org.protege.editor.core.ui.action.ProtegeAction;
import org.protege.editor.core.ui.error.ErrorLogPanel;
import java.awt.event.ActionEvent;

public final class NewAspectOntologyAction extends ProtegeAction {
    @Override public void initialise() {}
    @Override public void dispose() {}

    @Override
    public void actionPerformed(ActionEvent event) {
        try {
            ProtegeManager.getInstance().createAndSetupNewEditorKit(new AspectOWLEditorKitFactory());
        } catch (Exception e) {
            ErrorLogPanel.showErrorDialog(e);
        }
    }
}
