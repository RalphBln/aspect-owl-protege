package xyz.aspectowl.owlapi.model.impl;

import java.lang.reflect.Method;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.util.OWLBaseVisitorExAdapter;
import org.semanticweb.owlapi.util.OWLObjectDuplicator;

/**
 * OWL API 4 passes its own visitors to custom axioms, including during
 * OWLEntityRenamer.changeIRI. Only protected methods expose their result slots.
 * Call those methods on the supplied visitor without changing any shared state.
 */
final class OWLAPIVisitorSupport {
    private static final Method SET_RESULT = method(OWLObjectDuplicator.class, "setLastObject");
    private static final Method DEFAULT = method(OWLBaseVisitorExAdapter.class, "doDefault");

    private OWLAPIVisitorSupport() {}

    private static Method method(Class<?> type, String name) {
        try {
            Method method = type.getDeclaredMethod(name, Object.class);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static void setResult(OWLObjectDuplicator visitor, OWLAxiom result) {
        invoke(SET_RESULT, visitor, result);
    }

    static Object defaultValue(OWLBaseVisitorExAdapter<?, ?> visitor, OWLAxiom axiom) {
        return invoke(DEFAULT, visitor, axiom);
    }

    private static Object invoke(Method method, Object visitor, OWLAxiom axiom) {
        try {
            return method.invoke(visitor, axiom);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot dispatch aspect assertion to " + visitor.getClass(), e);
        }
    }
}
