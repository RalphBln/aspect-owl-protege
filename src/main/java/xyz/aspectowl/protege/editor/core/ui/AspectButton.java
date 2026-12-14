package xyz.aspectowl.protege.editor.core.ui;

import com.google.common.html.HtmlEscapers;
import org.protege.editor.owl.OWLEditorKit;
import org.protege.editor.owl.ui.UIHelper;
import xyz.aspectowl.owlapi.model.impl.AspectOWLAxiomInstance;
import xyz.aspectowl.protege.editorkit.AspectOWLEditorKit;
import xyz.aspectowl.protege.views.AspectAssertionPanel;
import javax.swing.*;
import xyz.aspectowl.owlapi.model.OWLAspectManager;
import org.protege.editor.core.ui.list.MListButton;

import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLOntology;

import java.awt.*;

public class AspectButton extends MListButton {

    private static final Color ROLL_OVER_COLOR = new Color(0, 0, 0);

    private static final Image ICON = new ImageIcon(AspectButton.class.getResource("/aspectButton.png")).getImage();
    private final OWLAxiom axiom;
    private final OWLOntology ontology;
    private final OWLAspectManager aspectManager;

    public static AspectButton create(OWLEditorKit kit, OWLOntology source, OWLAxiom axiom) {
        var ontology = source == null ? kit.getModelManager().getActiveOntology() : source;
        var manager = AspectOWLEditorKit.getAspectManager(kit);
        var button = new AspectButton(axiom, ontology, manager);
        button.setActionListener(event -> {
            var panel = new AspectAssertionPanel(kit);
            try {
                panel.setAxiom(new AspectOWLAxiomInstance(axiom, ontology, manager));
                new UIHelper(kit).showDialog("Aspects for " + axiom.getAxiomType() + " axiom",
                        panel, JOptionPane.DEFAULT_OPTION);
            } finally {
                panel.dispose();
            }
        });
        return button;
    }

    public AspectButton(OWLAxiom axiom, OWLOntology ontology, OWLAspectManager aspectManager) {
        super("Aspects", ROLL_OVER_COLOR, null);
        this.axiom = axiom;
        this.ontology = ontology;
        this.aspectManager = aspectManager;
    }

    @Override
    public Color getBackground() {
        if (aspectManager.hasAssertedAspects(ontology, axiom)) {
            return Color.ORANGE;
        }
        else {
            return super.getBackground();
        }
    }
    void paint(Graphics2D graphics, boolean hover) {
        var g = (Graphics2D) graphics.create();
        try {
            var area = getBounds();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(hover ? getRollOverColor() : getBackground());
            g.fillOval(area.x, area.y, area.width, area.height);
            paintButtonContent(g);
        } finally {
            g.dispose();
        }
    }

    @Override
    public void paintButtonContent(Graphics2D g) {

        var bounds = getBounds();
        g.drawImage(ICON, bounds.x, bounds.y, bounds.width, bounds.height, null);
    }

    @Override
    public String getName() {
        if (aspectManager.hasAssertedAspects(ontology, axiom)) {
            StringBuilder buf = new StringBuilder("<html><b>View or edit aspects referencing this axiom.</b><ul>");
            aspectManager.getAssertedAspects(ontology, axiom).forEach(aspect -> buf.append("<li>").append(HtmlEscapers.htmlEscaper().escape(aspect.toString())));
            buf.append("</ul></html>");
            return buf.toString();
        }
        return "This axiom is not target of any aspect. Click to add aspects.";
    }
}
