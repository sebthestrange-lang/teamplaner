package de.teamplaner.advice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.info.BuildProperties;

import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalModelAdviceTest {

    private static String version(Map<String, Object> beans) {
        return new GlobalModelAdvice(new StaticListableBeanFactory(beans).getBeanProvider(BuildProperties.class)).appVersion();
    }

    @Test
    void appVersion_mitBuildInfos_ohneSnapshotZusatz() {
        Properties build = new Properties();
        build.setProperty("version", "1.2.3-SNAPSHOT");

        assertThat(version(Map.of("build", new BuildProperties(build)))).isEqualTo("1.2.3");
    }

    @Test
    void appVersion_beimStartAusDerIdeOhneBuildInfos_zeigtDev() {
        assertThat(version(Map.of())).isEqualTo("dev");
    }
}
