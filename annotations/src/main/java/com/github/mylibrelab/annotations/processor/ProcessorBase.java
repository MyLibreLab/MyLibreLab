package com.github.mylibrelab.annotations.processor;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;

import javax.annotation.processing.AbstractProcessor;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;

public abstract class ProcessorBase extends AbstractProcessor {

    protected static final boolean ANNOTATIONS_UNCLAIMED = false;

    protected boolean verifyMetaAnnotatedElement(final Element element) {
        if (element.getAnnotation(Inherited.class) != null) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, "cannot be @Inherited");
            return false;
        }
        Target target = element.getAnnotation(Target.class);
        if (target == null) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, "must be marked with @Target");
            return false;
        }
        if (target.value().length == 0) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                    "must have at least one element type in @Target");
            return false;
        }
        for (ElementType type : target.value()) {
            if (type != ElementType.TYPE) {
                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                        "should not be permitted on element type " + type);
                return false;
            }
        }
        return true;
    }

    protected boolean isVoid(final TypeMirror typeMirror) {
        var voidMirror = processingEnv.getTypeUtils().getNoType(TypeKind.VOID);
        return processingEnv.getTypeUtils().isSameType(voidMirror, typeMirror);
    }

    protected AnnotationValue[] getAnnotationValues(final AnnotationMirror annotation, final String... names) {
        Map<? extends ExecutableElement, ? extends AnnotationValue> elementValues = annotation != null
                ? annotation.getElementValues()
                : Collections.emptyMap();
        var values = new AnnotationValue[names.length];
        for (var entry : elementValues.entrySet()) {
            var name = entry.getKey().getSimpleName().toString();
            for (int i = 0; i < names.length; i++) {
                if (names[i].equals(name)) {
                    values[i] = entry.getValue();
                }
            }
        }
        return values;
    }

    protected <T> TypeElement getTypeElement(final Class<T> classType) {
        return processingEnv.getElementUtils().getTypeElement(classType.getName());
    }

    protected <T> TypeMirror getTypeMirror(final Class<T> classType) {
        return getTypeElement(classType).asType();
    }

    protected TypeElement asTypeElement(final TypeMirror typeMirror) {
        return (TypeElement) processingEnv.getTypeUtils().asElement(typeMirror);
    }

    protected AnnotationMirror getAnnotationMirror(final TypeElement element, final TypeMirror annotationType) {
        return element
                .getAnnotationMirrors().stream().filter(mir -> processingEnv.getTypeUtils()
                        .isSameType(mir.getAnnotationType().asElement().asType(), annotationType))
                .findFirst().orElse(null);
    }

    protected void info(final String info) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.NOTE, info + "\r\n");
    }

    protected void error(final String error, final Element e, final AnnotationMirror a, final AnnotationValue v) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, error + "\r\n", e, a, v);
    }

    protected void error(final String error, final Element e, final AnnotationMirror a) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, error + "\r\n", e, a);
    }

    protected void error(final String error, final Element e) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, error + "\r\n", e);
    }

    protected void error(final String error) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, error + "\r\n");
    }

    protected void error(final Exception e) {
        var out = new ByteArrayOutputStream();
        e.printStackTrace(new PrintWriter(out));
        error(e.toString() + "\r\n" + out.toString(StandardCharsets.UTF_8));
    }

    protected void warning(final String warning, final Element e, final AnnotationMirror a, final AnnotationValue v) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.WARNING, warning + "\r\n", e, a, v);
    }

    protected void warning(final String warning, final Element e, final AnnotationMirror a) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.WARNING, warning + "\r\n", e, a);
    }

    protected void warning(final String warning, final Element e) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.WARNING, warning + "\r\n", e);
    }

    protected void warning(final String warning) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.WARNING, warning + "\r\n");
    }
}
