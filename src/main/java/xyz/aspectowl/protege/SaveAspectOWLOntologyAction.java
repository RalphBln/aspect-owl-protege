package xyz.aspectowl.protege;

import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.util.Set;
import org.protege.editor.core.ui.error.ErrorLogPanel;
import org.protege.editor.owl.ui.UIHelper;
import org.protege.editor.owl.ui.action.ProtegeOWLAction;
import org.semanticweb.owlapi.io.OWLRendererException;
import xyz.aspectowl.protege.editorkit.AspectOWLEditorKit;
import xyz.aspectowl.renderer.AspectOWLFunctionalSyntaxRenderer;

/** Export a copy without changing the active document location or format. */
public class SaveAspectOWLOntologyAction extends ProtegeOWLAction {
    @Override public void initialise() {}
    @Override public void dispose() {}

    @Override
    public void actionPerformed(ActionEvent event) {
        File file = new UIHelper(getOWLEditorKit()).saveOWLFile("Save aspect-oriented ontology", Set.of(".aofn"));
        if (file == null) {
            return;
        }
        var renderer = new AspectOWLFunctionalSyntaxRenderer(AspectOWLEditorKit.getAspectManager(getEditorKit()));
        try {
            var writer = new StringWriter();
            renderer.render(getOWLModelManager().getActiveOntology(), writer);
            Files.writeString(file.toPath(), writer.toString());
        } catch (IOException | OWLRendererException e) {
            ErrorLogPanel.showErrorDialog(e);
        }
    }
}
