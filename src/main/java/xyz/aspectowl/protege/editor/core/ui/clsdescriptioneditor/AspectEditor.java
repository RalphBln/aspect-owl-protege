package xyz.aspectowl.protege.editor.core.ui.clsdescriptioneditor;

import org.protege.editor.core.ui.util.InputVerificationStatusChangedListener;
import org.protege.editor.core.ui.util.VerifiedInputEditor;
import org.protege.editor.owl.OWLEditorKit;
import org.protege.editor.owl.ui.UIHelper;
import org.protege.editor.owl.ui.editor.OWLClassDescriptionEditor;
import org.semanticweb.owlapi.model.OWLClassExpression;
import xyz.aspectowl.owlapi.model.OWLAspectAssertionAxiom;

import javax.swing.*;
import java.awt.BorderLayout;
import java.util.Optional;

/** Use Protégé's installed class expression panels and expose their validation to the dialog. */
public final class AspectEditor extends JPanel implements VerifiedInputEditor {
    private final OWLClassDescriptionEditor editor;

    private AspectEditor(OWLEditorKit kit, OWLAspectAssertionAxiom original) {
        super(new BorderLayout());
        OWLClassExpression initial = original == null ? null : original.getAspect().asClassExpression();
        editor = kit.getWorkspace().getOWLComponentFactory()
                .getOWLClassDescriptionEditor(initial, OWLAspectAssertionAxiom.TYPE);
        add(editor.getEditorComponent(), BorderLayout.CENTER);
    }

    public static Optional<OWLClassExpression> show(OWLEditorKit kit, OWLAspectAssertionAxiom original) {
        var panel = new AspectEditor(kit, original);
        try {
            String title = original == null ? "Create Aspect" : "Axiom Aspect";
            int result = new UIHelper(kit).showValidatingDialog(title, panel, null);
            return result == JOptionPane.OK_OPTION ? Optional.ofNullable(panel.editor.getEditedObject()) : Optional.empty();
        } finally {
            panel.editor.dispose();
        }
    }

    @Override
    public void addStatusChangedListener(InputVerificationStatusChangedListener listener) {
        editor.addStatusChangedListener(listener);
    }

    @Override
    public void removeStatusChangedListener(InputVerificationStatusChangedListener listener) {
        editor.removeStatusChangedListener(listener);
    }
}
