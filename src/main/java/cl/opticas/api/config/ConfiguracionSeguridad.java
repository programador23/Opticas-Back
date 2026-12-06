package cl.opticas.api.config;

import cl.opticas.api.auditoria.InterceptorAuditoria;
import cl.opticas.api.auditoria.ServicioAuditoria;
import cl.opticas.api.auth.FiltroJwt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class ConfiguracionSeguridad implements WebMvcConfigurer {

    private final FiltroJwt filtroJwt;
    private final String origenesPermitidos;
    private final InterceptorAuditoria interceptorAuditoria;
    private final ServicioAuditoria servicioAuditoria;

    public ConfiguracionSeguridad(FiltroJwt filtroJwt,
                                  @Value("${app.cors.allowed-origins}") String origenesPermitidos,
                                  InterceptorAuditoria interceptorAuditoria,
                                  ServicioAuditoria servicioAuditoria) {
        this.filtroJwt = filtroJwt;
        this.origenesPermitidos = origenesPermitidos;
        this.interceptorAuditoria = interceptorAuditoria;
        this.servicioAuditoria = servicioAuditoria;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(interceptorAuditoria).addPathPatterns("/api/**");
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain cadenaFiltros(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(cabeceras -> cabeceras
                        // La API solo devuelve JSON: nada de plugins ni de
                        // incrustar respuestas en un iframe.
                        .contentTypeOptions(opciones -> {
                        })
                        .frameOptions(marco -> marco.deny())
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .addHeaderWriter(new StaticHeadersWriter(
                                "Content-Security-Policy",
                                "default-src 'none'; frame-ancestors 'none'; base-uri 'none'"))
                        .addHeaderWriter(new StaticHeadersWriter(
                                "Permissions-Policy",
                                "geolocation=(), microphone=(), camera=()"))
                        // HSTS solo se emite cuando la peticion llego por
                        // HTTPS. Con forward-headers-strategy el proxy de
                        // Cloud Run se reconoce y en local no se envia.
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31_536_000)
                                .preload(false)))
                .authorizeHttpRequests(autorizacion -> autorizacion
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/auth/login", "/api/auth/google", "/actuator/health",
                                "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/publico/opticas/*/reserva",
                                "/api/publico/opticas/*/disponibilidad").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/opticas/*/logo").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/publico/planes").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/publico/registro").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/publico/registro-con-logo").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/publico/opticas/*/reservas").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/publico/pagos/webhook").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(filtroJwt, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(manejo -> manejo
                        .authenticationEntryPoint((request, response, ex) ->
                                response.sendError(401, "No autenticado"))
                        .accessDeniedHandler((request, response, ex) -> {
                            servicioAuditoria.registrarDenegado(request, "Sin permisos");
                            response.sendError(403, "Sin permisos");
                        }));
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuracion = new CorsConfiguration();
        configuracion.setAllowedOrigins(Arrays.stream(origenesPermitidos.split(","))
                .map(String::trim)
                .filter(origen -> !origen.isEmpty())
                .toList());
        configuracion.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuracion.setAllowedHeaders(List.of("*"));
        configuracion.setExposedHeaders(List.of("Content-Disposition"));
        configuracion.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/**", configuracion);
        return fuente;
    }
}
