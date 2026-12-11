package kz.kbtu.onlinecourses.common.web;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.handler.HandlerMappingIntrospector;

import static org.assertj.core.api.Assertions.assertThat;

class StarterSecurityConfigurationTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    StarterSecurityConfiguration.class,
                    SecurityAutoConfiguration.class
            ))
            .withUserConfiguration(MvcTestConfiguration.class);

    @Test
    void providesFailClosedChainWhenNoServiceChainExists() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(SecurityFilterChain.class);
            assertThat(context).hasBean("starterServiceSecurity");
        });
    }

    @Test
    void backsOffWhenServiceDefinesSecurityChain() {
        contextRunner.withUserConfiguration(ServiceSecurityConfiguration.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(SecurityFilterChain.class);
                    assertThat(context).hasBean("serviceSecurityFilterChain");
                    assertThat(context).doesNotHaveBean("starterServiceSecurity");
                });
    }

    @Configuration(proxyBeanMethods = false)
    static class MvcTestConfiguration {
                @Bean(name = "mvcHandlerMappingIntrospector")
                HandlerMappingIntrospector handlerMappingIntrospector() {
                    return new HandlerMappingIntrospector();
                }
    }

    @Configuration(proxyBeanMethods = false)
    static class ServiceSecurityConfiguration {
        @Bean
        SecurityFilterChain serviceSecurityFilterChain(HttpSecurity http) throws Exception {
            return http.authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
                    .build();
        }
    }
}
