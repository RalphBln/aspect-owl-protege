package xyz.aspectowl.protege.editorkit;

import org.protege.editor.core.ProtegeManager;
import org.protege.editor.core.ui.action.ProtegeAction;
import org.protege.editor.core.ui.error.ErrorLogPanel;
import org.protege.editor.core.ui.util.UIUtil;
import org.protege.editor.owl.ui.UIHelper;

import java.awt.Component;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.HashSet;

public final class OpenAspectOntologyAction extends ProtegeAction {
    @Override public void initialise() {}
    @Override public void dispose() {}

    static File chooseFile(Component parent) {
        var extensions = new HashSet<>(UIHelper.OWL_EXTENSIONS);
        extensions.add(".aofn");
        return UIUtil.openFile(parent, "Select an OWL file", "AspectOWL and OWL files", extensions);
    }

    @Override
    public void actionPerformed(ActionEvent event) {
        File file = chooseFile(getWorkspace());
        if (file != null) {
            try {
                ProtegeManager.getInstance().createAndSetupNewEditorKit(new AspectOWLEditorKitFactory(), file.toURI());
            } catch (Exception e) {
                ErrorLogPanel.showErrorDialog(e);
            }
        }
    }
}
