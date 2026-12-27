package bf.gov.dgsi.demat.config;

import bf.gov.dgsi.demat.audit.AuditInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Autowired
    private AuditInterceptor auditInterceptor;

    /**
     * Les motifs sont relatifs au context-path (server.servlet.context-path=/api) :
     * une requête sur /api/dossiers est vue par Spring MVC comme /dossiers.
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(auditInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/actuator/**", "/health/**");
    }
}
