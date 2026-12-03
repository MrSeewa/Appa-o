package com.example.evento.security;

import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import feign.RequestInterceptor;
import feign.RequestTemplate;

@Component
public class FeignAuthInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        ServletRequestAttributes atributos = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (atributos != null) {
            String cabeceraAuth = atributos.getRequest().getHeader("Authorization");
            if (cabeceraAuth != null && !cabeceraAuth.isBlank()) {
                template.header("Authorization", cabeceraAuth);
            }
        }
    }
}
