package org.figuramc.figura.entries;

import org.figuramc.figura.avatar.Avatar;

import java.util.Collection;

public interface FiguraAPI {
    FiguraAPI build(Avatar avatar);
    String getName();
    Collection<Class<?>> getWhitelistedClasses();
    Collection<Class<?>> getDocsClasses();
}
