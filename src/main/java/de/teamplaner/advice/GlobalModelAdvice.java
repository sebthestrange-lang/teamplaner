package de.teamplaner.advice;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {

    private final String version;

    /** Die Build-Infos erzeugt Maven – beim Start direkt aus der IDE können sie fehlen. */
    public GlobalModelAdvice(ObjectProvider<BuildProperties> buildProperties) {
        BuildProperties build = buildProperties.getIfAvailable();
        this.version = build != null ? build.getVersion().replace("-SNAPSHOT", "") : "dev";
    }

    @ModelAttribute("appVersion")
    public String appVersion() {
        return version;
    }
}
