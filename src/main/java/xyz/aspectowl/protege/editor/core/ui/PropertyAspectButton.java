package xyz.aspectowl.protege.editor.core.ui;

import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import xyz.aspectowl.protege.editorkit.AspectOWLEditorKit;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ItemListener;

/** Property characteristics use check boxes instead of OWLFrameList rows. */
public final class PropertyAspectButton extends JButton {
    private static final int SIZE = 20;
    private final LayoutManager originalLayout;
    private final JCheckBox box;
    private final Border original;
    private final boolean data;
    private final AspectOWLEditorKit kit;
    private final ItemListener selection = e -> setVisible(isSelectedCharacteristic());
    private final ComponentAdapter resize = new ComponentAdapter() {
        @Override public void componentResized(ComponentEvent event) { position(); }
    };

    public PropertyAspectButton(JCheckBox box, boolean data, AspectOWLEditorKit kit) {
        this.box = box;
        this.data = data;
        this.kit = kit;
        original = box.getBorder();
        originalLayout = box.getLayout();
        // AbstractButton otherwise creates an OverlayLayout for its first child,
        // which sizes the entire check box to the dimensions of the child.
        box.setLayout(null);
        box.setBorder(BorderFactory.createCompoundBorder(original, BorderFactory.createEmptyBorder(0, 0, 0, SIZE + 6)));
        setBorderPainted(false);
        setContentAreaFilled(false);
        setToolTipText("Aspects");
        setFocusable(false);
        setMargin(new Insets(0, 0, 0, 0));
        setVisible(isSelectedCharacteristic());
        box.add(this);
        position();
        box.addItemListener(selection);
        box.addComponentListener(resize);
        addActionListener(event -> {
            OWLAxiom axiom = characteristic();
            if (axiom != null) {
                AspectButton.create(kit, sourceOf(axiom), axiom).getActionListener().actionPerformed(event);
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        OWLAxiom axiom = characteristic();
        if (axiom != null) {
            var button = AspectButton.create(kit, sourceOf(axiom), axiom);
            button.setSize(SIZE);
            button.paint((Graphics2D) g, getModel().isRollover());
        }
    }

    private OWLOntology sourceOf(OWLAxiom axiom) {
        var model = kit.getModelManager();
        return model.getActiveOntologies().stream().filter(o -> o.containsAxiomIgnoreAnnotations(axiom))
                .findFirst().orElse(model.getActiveOntology());
    }

    private void position() {
        setBounds(box.getWidth() - SIZE - 3, (box.getHeight() - SIZE) / 2, SIZE, SIZE);
    }

    private boolean isSelectedCharacteristic() {
        return box.isSelected() && characteristic() != null;
    }

    private OWLAxiom characteristic() {
        var factory = kit.getModelManager().getOWLDataFactory();
        var selected = kit.getWorkspace().getOWLSelectionModel();
        if (data) {
            var property = selected.getLastSelectedDataProperty();
            return property == null ? null : factory.getOWLFunctionalDataPropertyAxiom(property);
        }
        var property = selected.getLastSelectedObjectProperty();
        if (property == null) {
            return null;
        }
        return switch (box.getText()) {
            case "Functional" -> factory.getOWLFunctionalObjectPropertyAxiom(property);
            case "Inverse functional" -> factory.getOWLInverseFunctionalObjectPropertyAxiom(property);
            case "Transitive" -> factory.getOWLTransitiveObjectPropertyAxiom(property);
            case "Symmetric" -> factory.getOWLSymmetricObjectPropertyAxiom(property);
            case "Asymmetric" -> factory.getOWLAsymmetricObjectPropertyAxiom(property);
            case "Reflexive" -> factory.getOWLReflexiveObjectPropertyAxiom(property);
            case "Irreflexive" -> factory.getOWLIrreflexiveObjectPropertyAxiom(property);
            default -> null;
        };
    }

    public void dispose() {
        box.removeItemListener(selection);
        box.removeComponentListener(resize);
        box.remove(this);
        box.setBorder(original);
        box.setLayout(originalLayout);
    }
}
