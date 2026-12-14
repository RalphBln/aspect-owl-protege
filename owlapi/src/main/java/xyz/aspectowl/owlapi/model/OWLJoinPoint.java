package xyz.aspectowl.owlapi.model;

import org.semanticweb.owlapi.model.OWLAnnotationSubject;

/**
 * Encapsulates OWL entities that may act as an aspect joint point (IRIs and anonymous individuals).
 */
public record OWLJoinPoint(OWLAnnotationSubject subject) {
    public OWLAnnotationSubject getSubject() {
        return subject;
    }
}
