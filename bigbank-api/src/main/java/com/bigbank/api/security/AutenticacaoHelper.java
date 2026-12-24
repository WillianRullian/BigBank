package com.bigbank.api.security;

import com.bigbank.application.dto.AtorAutenticado;
import com.bigbank.domain.model.usuario.PerfilAcesso;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class AutenticacaoHelper {

    public AtorAutenticado extrairAtor(Authentication authentication) {
        Jwt jwt = extrairJwt(authentication);
        String subject = jwt.getSubject();
        String perfilClaim = jwt.getClaimAsString("perfil");
        if (subject == null || subject.isBlank() || perfilClaim == null || perfilClaim.isBlank()) {
            throw new AccessDeniedException("Token JWT ausente ou inválido.");
        }
        try {
            return new AtorAutenticado(UUID.fromString(subject), PerfilAcesso.valueOf(perfilClaim));
        } catch (IllegalArgumentException ex) {
            throw new AccessDeniedException("Token JWT ausente ou inválido.", ex);
        }
    }

    public UUID extrairUsuarioId(Authentication authentication) {
        return extrairAtor(authentication).usuarioId();
    }

    public PerfilAcesso extrairPerfil(Authentication authentication) {
        return extrairAtor(authentication).perfil();
    }

    public void exigirAcessoAoTitular(Authentication authentication, UUID titularId) {
        AtorAutenticado ator = extrairAtor(authentication);
        if (ator.isGestor()) {
            return;
        }
        if (!ator.usuarioId().equals(titularId)) {
            throw new AccessDeniedException("Acesso negado ao recurso de outro titular.");
        }
    }

    private static Jwt extrairJwt(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new AccessDeniedException("Token JWT ausente ou inválido.");
        }
        return jwt;
    }
}
