package xyz.aspectowl.protege.editor.core.ui;

import org.protege.editor.owl.ui.renderer.OWLClassIcon;

import java.awt.Color;
import java.util.function.BooleanSupplier;

public class OWLAspectIcon extends OWLClassIcon {
    public static final Color COLOR = new Color(31, 182, 170);

    private final BooleanSupplier inAdvice;

    public OWLAspectIcon() {
        this(Type.PRIMITIVE);
    }

    public OWLAspectIcon(Type type) {
        this(type, FillType.FILLED);
    }

    public OWLAspectIcon(Type type, FillType fillType) {
        this(type, fillType, () -> true);
    }

    public OWLAspectIcon(Type type, FillType fillType, BooleanSupplier inAdvice) {
        super(type, fillType);
        this.inAdvice = inAdvice;
    }

    @Override
    public Color getEntityColor() {
        // The entity banner retains the same icon until the selection changes.
        return inAdvice.getAsBoolean() ? COLOR : super.getEntityColor();
    }
}
