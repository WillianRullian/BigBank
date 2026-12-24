package com.bigbank.api;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bigbank_api_for_ui_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Endpoints de apoio à UI, RBAC e CORS (Milestone 3)")
class ApiForUiEndToEndTest {

    @Autowired
    private MockMvc mvc;

    private final ObjectMapper mapper = new ObjectMapper()
            .findAndRegisterModules()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    private JsonNode login(String identificador, String senha) throws Exception {
        String body = mapper.writeValueAsString(Map.of("identificador", identificador, "senha", senha));
        String resp = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return mapper.readTree(resp);
    }

    private String getRaw(String url, String token, int expectedStatus) throws Exception {
        var req = get(url);
        if (token != null) {
            req.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(req)
                .andExpect(status().is(expectedStatus))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private JsonNode getJson(String url, String token, int expectedStatus) throws Exception {
        return mapper.readTree(getRaw(url, token, expectedStatus));
    }

    private JsonNode postJson(String url, String token, Object payload, int expectedStatus) throws Exception {
        String body = mapper.writeValueAsString(payload);
        String resp = mvc.perform(post(url)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is(expectedStatus))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return mapper.readTree(resp);
    }

    private void assertDashboardClienteEsperado(JsonNode dashboard) {
        assertThat(dashboard.get("saldoTotalContas").decimalValue())
                .isEqualByComparingTo(new BigDecimal("5119.70"));
        assertThat(dashboard.get("quantidadeContasAtivas").asInt()).isEqualTo(2);
        assertThat(dashboard.get("faturaTotalCartoes").decimalValue())
                .isEqualByComparingTo(new BigDecimal("520.50"));
        assertThat(dashboard.get("limiteDisponivelTotalCartoes").decimalValue())
                .isEqualByComparingTo(new BigDecimal("7479.50"));
        assertThat(dashboard.get("quantidadeProdutosAtivos").asInt()).isEqualTo(4);
        assertThat(dashboard.get("contas")).hasSize(2);
        assertThat(dashboard.get("produtos")).hasSize(4);
        assertThat(dashboard.get("ultimasTransacoes")).hasSize(5);
    }

    @Test
    @Order(1)
    @DisplayName("GET /api/v1/auth/me deve retornar 401 sem token e dados da sessão para GESTOR e CLIENTE")
    void deveRetornarSessaoAtualAutenticada() throws Exception {
        // Sem autenticação
        mvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());

        // Como GESTOR
        String adminToken = login("admin.bigbank", "Admin@BigBank2026").get("accessToken").asText();
        JsonNode meGestor = getJson("/api/v1/auth/me", adminToken, 200);
        assertThat(meGestor.get("perfil").asText()).isEqualTo("GESTOR");
        assertThat(meGestor.get("identificador").asText()).isEqualTo("admin.bigbank");
        assertThat(meGestor.get("nome").asText()).isEqualTo("Administrador BigBank");

        // Como CLIENTE
        String clienteToken = login("teste@bigbank.dev", "Teste@BigBank2026").get("accessToken").asText();
        JsonNode meCliente = getJson("/api/v1/auth/me", clienteToken, 200);
        assertThat(meCliente.get("perfil").asText()).isEqualTo("CLIENTE");
        assertThat(meCliente.get("identificador").asText()).isEqualTo("teste@bigbank.dev");
        assertThat(meCliente.get("nome").asText()).isEqualTo("Maria Clara Teste");
    }

    @Test
    @Order(2)
    @DisplayName("GET /api/v1/auth/gestores deve exigir ROLE_GESTOR e não vazar campos de senha")
    void deveListarGestoresApenasParaGestorSemVazarSenha() throws Exception {
        String clienteToken = login("teste@bigbank.dev", "Teste@BigBank2026").get("accessToken").asText();
        mvc.perform(get("/api/v1/auth/gestores")
                        .header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());

        String adminToken = login("admin.bigbank", "Admin@BigBank2026").get("accessToken").asText();
        String raw = getRaw("/api/v1/auth/gestores", adminToken, 200);
        assertThat(raw).doesNotContain("senhaHash", "senha");

        JsonNode page = mapper.readTree(raw);
        assertThat(page.get("totalElementos").asLong()).isGreaterThanOrEqualTo(1L);
        assertThat(page.get("itens")).isNotEmpty();

        boolean encontrouAdmin = false;
        for (JsonNode gestor : page.get("itens")) {
            if ("admin.bigbank".equals(gestor.get("login").asText())) {
                encontrouAdmin = true;
                assertThat(gestor.get("nome").asText()).isEqualTo("Administrador BigBank");
                assertThat(gestor.get("ativo").asBoolean()).isTrue();
            }
        }
        assertThat(encontrouAdmin).isTrue();
    }

    @Test
    @Order(3)
    @DisplayName("GET /api/v1/contas/{numero}/titular-resumo deve exigir auth, mascarar CPF, omitir PII e retornar 404 para inexistente")
    void deveRetornarResumoTitularComMascaraESemPii() throws Exception {
        // Sem autenticação -> 401
        mvc.perform(get("/api/v1/contas/1001/titular-resumo"))
                .andExpect(status().isUnauthorized());

        String clienteToken = login("teste@bigbank.dev", "Teste@BigBank2026").get("accessToken").asText();
        String raw = getRaw("/api/v1/contas/1001/titular-resumo", clienteToken, 200);

        assertThat(raw).doesNotContain(
                "52998224725",
                "teste@bigbank.dev",
                "99876",
                "Paulista",
                "saldo"
        );

        JsonNode resumo = mapper.readTree(raw);
        assertThat(resumo.get("numeroConta").asLong()).isEqualTo(1001L);
        assertThat(resumo.get("tipo").asText()).isEqualTo("CONTA_CORRENTE");
        assertThat(resumo.get("ativa").asBoolean()).isTrue();
        assertThat(resumo.get("nomeTitular").asText()).isEqualTo("Maria Clara Teste");
        assertThat(resumo.get("cpfMascarado").asText()).isEqualTo("***.982.247-**");

        // Conta inexistente -> 404
        getJson("/api/v1/contas/999999/titular-resumo", clienteToken, 404);
    }

    @Test
    @Order(4)
    @DisplayName("GET /api/v1/dashboard/gestor deve exigir ROLE_GESTOR e retornar agregados SQL coerentes com o seed")
    void deveRetornarDashboardGestorComAgregadosDoSeed() throws Exception {
        String clienteToken = login("teste@bigbank.dev", "Teste@BigBank2026").get("accessToken").asText();
        mvc.perform(get("/api/v1/dashboard/gestor")
                        .header("Authorization", "Bearer " + clienteToken))
                .andExpect(status().isForbidden());

        String adminToken = login("admin.bigbank", "Admin@BigBank2026").get("accessToken").asText();
        JsonNode dashboard = getJson("/api/v1/dashboard/gestor", adminToken, 200);

        assertThat(dashboard.get("totalClientesAtivos").asLong()).isGreaterThanOrEqualTo(1L);
        assertThat(dashboard.get("totalContasAtivas").asLong()).isGreaterThanOrEqualTo(2L);
        assertThat(dashboard.get("saldoTotalSobCustodia").decimalValue())
                .isGreaterThanOrEqualTo(new BigDecimal("5119.70"));

        Set<String> tiposConta = new HashSet<>();
        for (JsonNode item : dashboard.get("contasPorTipo")) {
            tiposConta.add(item.get("tipo").asText());
        }
        assertThat(tiposConta).contains("CONTA_CORRENTE", "CONTA_POUPANCA");

        assertThat(dashboard.get("totalProdutosAtivos").asLong()).isGreaterThanOrEqualTo(4L);
        assertThat(dashboard.get("produtosPorTipo")).hasSize(4);

        assertThat(dashboard.get("transacoesUltimas24h").asLong()).isGreaterThanOrEqualTo(8L);
        assertThat(dashboard.get("volumeUltimas24h").decimalValue())
                .isGreaterThan(BigDecimal.ZERO);
    }

    @Test
    @Order(5)
    @DisplayName("GET /api/v1/dashboard/cliente/{clienteId} deve permitir titular e GESTOR, e bloquear outro CLIENTE")
    void deveRetornarDashboardClienteComRbac() throws Exception {
        String adminToken = login("admin.bigbank", "Admin@BigBank2026").get("accessToken").asText();
        JsonNode mariaLogin = login("teste@bigbank.dev", "Teste@BigBank2026");
        String mariaToken = mariaLogin.get("accessToken").asText();
        String mariaId = mariaLogin.get("usuario").get("id").asText();

        // Titular acessa próprio dashboard
        JsonNode dashboardTitular = getJson("/api/v1/dashboard/cliente/" + mariaId, mariaToken, 200);
        assertDashboardClienteEsperado(dashboardTitular);

        // GESTOR acessa dashboard da titular
        JsonNode dashboardGestor = getJson("/api/v1/dashboard/cliente/" + mariaId, adminToken, 200);
        assertDashboardClienteEsperado(dashboardGestor);

        // Segundo cliente não pode acessar dashboard de Maria -> 403 /acesso-negado
        postJson("/api/v1/clientes", adminToken, Map.of(
                "nome", "Outro Cliente Dashboard",
                "cpf", "39053344705",
                "dataNascimento", "1991-05-10",
                "endereco", "Rua Teste, 10 - São Paulo, SP",
                "telefone", "(11) 97777-6666",
                "email", "outro.dashboard@bigbank.dev",
                "senha", "Outro@BigBank2026"
        ), 201);
        String outroToken = login("outro.dashboard@bigbank.dev", "Outro@BigBank2026").get("accessToken").asText();

        JsonNode problem = getJson("/api/v1/dashboard/cliente/" + mariaId, outroToken, 403);
        assertThat(problem.get("status").asInt()).isEqualTo(403);
        assertThat(problem.get("type").asText()).endsWith("/acesso-negado");

        // Segundo cliente consegue consultar resumo público da conta 1001 de Maria
        JsonNode resumo = getJson("/api/v1/contas/1001/titular-resumo", outroToken, 200);
        assertThat(resumo.get("numeroConta").asLong()).isEqualTo(1001L);
        assertThat(resumo.get("cpfMascarado").asText()).isEqualTo("***.982.247-**");
    }

    @Test
    @Order(6)
    @DisplayName("OPTIONS /api/v1/contas deve responder preflight CORS permitindo If-None-Match e expondo ETag")
    void deveResponderPreflightCorsComETagEIfNoneMatch() throws Exception {
        MvcResult result = mvc.perform(options("/api/v1/contas")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization,If-None-Match"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getResponse().getHeader("Access-Control-Allow-Origin"))
                .isEqualTo("http://localhost:5173");

        List<String> allowHeaders = result.getResponse().getHeaders("Access-Control-Allow-Headers");
        assertThat(String.join(",", allowHeaders)).containsIgnoringCase("If-None-Match");

        List<String> exposeHeaders = result.getResponse().getHeaders("Access-Control-Expose-Headers");
        assertThat(String.join(",", exposeHeaders)).containsIgnoringCase("ETag");
    }

    @Test
    @Order(7)
    @DisplayName("GET /api/v1/auth/me deve retornar 401 para cliente desativado mesmo com JWT válido")
    void deveRetornar401EmAuthMeParaClienteDesativado() throws Exception {
        String adminToken = login("admin.bigbank", "Admin@BigBank2026").get("accessToken").asText();

        JsonNode tempCliente = postJson("/api/v1/clientes", adminToken, Map.of(
                "nome", "Cliente Temporario Inativo",
                "cpf", "11144477735",
                "dataNascimento", "1995-08-22",
                "endereco", "Av. Brasil, 200 - Rio de Janeiro, RJ",
                "telefone", "(21) 96666-5555",
                "email", "temp.inativo@bigbank.dev",
                "senha", "Temp@BigBank2026"
        ), 201);
        String tempId = tempCliente.get("id").asText();

        String tempToken = login("temp.inativo@bigbank.dev", "Temp@BigBank2026").get("accessToken").asText();

        // Enquanto ativo, /me responde 200
        getJson("/api/v1/auth/me", tempToken, 200);

        // Desativa cliente via admin
        mvc.perform(delete("/api/v1/clientes/" + tempId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // Com o JWT emitido anteriormente, /me agora deve responder 401
        mvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + tempToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(8)
    @DisplayName("deve aplicar validações de segurança em projeção, titular-resumo de conta inativa e login com CPF malformado")
    void deveAplicarValidacoesDeSeguranca() throws Exception {
        String adminToken = login("admin.bigbank", "Admin@BigBank2026").get("accessToken").asText();
        JsonNode mariaLogin = login("teste@bigbank.dev", "Teste@BigBank2026");
        String mariaToken = mariaLogin.get("accessToken").asText();
        String mariaId = mariaLogin.get("usuario").get("id").asText();

        // 1. Projeção de investimento com meses > 1200 -> HTTP 400
        JsonNode produtos = getJson("/api/v1/produtos/cliente/" + mariaId, mariaToken, 200);
        String invId = null;
        for (JsonNode p : produtos) {
            if ("INVESTIMENTO".equals(p.get("tipo").asText())) {
                invId = p.get("id").asText();
                break;
            }
        }
        assertThat(invId).isNotNull();
        getJson("/api/v1/produtos/investimentos/" + invId + "/projecao?meses=1201", mariaToken, 400);

        // 2. Titular-resumo de conta inativa -> HTTP 404
        JsonNode tempConta = postJson("/api/v1/contas/corrente", adminToken, Map.of(
                "clienteId", mariaId,
                "limiteChequeEspecial", BigDecimal.ZERO,
                "taxaManutencaoMensal", BigDecimal.ZERO
        ), 201);
        long numContaInativa = tempConta.get("numeroConta").asLong();
        mvc.perform(delete("/api/v1/contas/" + numContaInativa)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        getJson("/api/v1/contas/" + numContaInativa + "/titular-resumo", mariaToken, 404);

        // 3. Login com CPF envolvido por lixo -> HTTP 401
        String loginLixo = mapper.writeValueAsString(Map.of(
                "identificador", "foo52998224725bar",
                "senha", "Teste@BigBank2026"
        ));
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginLixo))
                .andExpect(status().isUnauthorized());
    }
}
