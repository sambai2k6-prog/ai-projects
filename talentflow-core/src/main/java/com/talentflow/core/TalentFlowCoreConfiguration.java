package com.talentflow.core;

import io.jmix.core.CoreConfiguration;
import io.jmix.core.annotation.JmixModule;
import io.jmix.data.DataConfiguration;
import io.jmix.eclipselink.EclipselinkConfiguration;
import org.springframework.context.annotation.Configuration;

/**
 * JMIX module descriptor for the TalentFlow Core library.
 *
 * <p>Declaring this class causes JMIX's {@code JmixModulesProcessor} to register
 * {@code com.talentflow.core} as a module base-package, which makes EclipseLink scan
 * all {@code @JmixEntity} / {@code @Entity} classes under that package and add them to
 * the main persistence unit.  Without this, entities defined in this library module are
 * invisible to the persistence unit and Spring Data JPA repositories cannot be created.
 *
 * <p>This class is auto-discovered via
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}.
 */
@Configuration
@JmixModule(dependsOn = {CoreConfiguration.class, DataConfiguration.class, EclipselinkConfiguration.class})
public class TalentFlowCoreConfiguration {
}
