package com.bigbank.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bigbank_api_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "bigbank.bootstrap.gestor.enabled=true",
        "bigbank.bootstrap.gestor.login=admin.teste",
        "bigbank.bootstrap.gestor.senha=SenhaGestor123"
})
@DisplayName("API ponta a ponta (auth, RBAC, contas e transferências)")
class ApiEndToEndTest {

    @Autowired
    private MockMvc mvc;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    private String login(String identificador, String senha) throws Exception {
        String body = mapper.writeValueAsString(java.util.Map.of("identificador", identificador, "senha", senha));
        String resp = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(resp).get("accessToken").asText();
    }

    private JsonNode postJson(String url, String token, Object payload, int expectedStatus) throws Exception {
        String resp = mvc.perform(post(url)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(payload)))
                .andExpect(status().is(expectedStatus))
                .andReturn().getResponse().getContentAsString();
        return resp.isBlank() ? null : mapper.readTree(resp);
    }

    @Test
    @DisplayName("fluxo completo: gestor cria clientes/contas, cliente opera e RBAC é respeitado")
    void fluxoCompleto() throws Exception {
        mvc.perform(get("/api/v1/clientes")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identificador\":\"admin.teste\",\"senha\":\"errada123\"}"))
                .andExpect(status().isUnauthorized());

        String gestor = login("admin.teste", "SenhaGestor123");

        JsonNode maria = postJson("/api/v1/clientes", gestor, java.util.Map.of(
                "nome", "Maria Silva", "cpf", "529.982.247-25", "dataNascimento", "1992-05-10",
                "endereco", "Av. Central, 100", "telefone", "(77) 99988-7766",
                "email", "maria@bigbank.com", "senha", "SenhaMaria123"), 201);
        JsonNode joao = postJson("/api/v1/clientes", gestor, java.util.Map.of(
                "nome", "João Souza", "cpf", "111.444.777-35", "dataNascimento", "1990-01-01",
                "endereco", "Rua A, 10", "telefone", "(77) 3424-1234",
                "email", "joao@bigbank.com", "senha", "SenhaJoao1234"), 201);

        // CPF duplicado -> 409
        postJson("/api/v1/clientes", gestor, java.util.Map.of(
                "nome", "Dup", "cpf", "52998224725", "dataNascimento", "1990-01-01",
                "endereco", "X", "telefone", "7799998888", "email", "dup@bigbank.com",
                "senha", "SenhaDup12345"), 409);

        JsonNode contaMaria = postJson("/api/v1/contas/corrente", gestor, java.util.Map.of(
                "clienteId", maria.get("id").asText(), "limiteChequeEspecial", 0, "taxaManutencaoMensal", 0), 201);
        JsonNode contaJoao = postJson("/api/v1/contas/corrente", gestor, java.util.Map.of(
                "clienteId", joao.get("id").asText(), "limiteChequeEspecial", 0, "taxaManutencaoMensal", 0), 201);
        long numMaria = contaMaria.get("numeroConta").asLong();
        long numJoao = contaJoao.get("numeroConta").asLong();

        String tokenMaria = login("maria@bigbank.com", "SenhaMaria123");

        postJson("/api/v1/contas/" + numMaria + "/depositos", tokenMaria, java.util.Map.of("valor", 500), 200);
        postJson("/api/v1/contas/transferencias", tokenMaria, java.util.Map.of(
                "contaOrigem", numMaria, "contaDestino", numJoao, "valor", 200, "descricao", "PIX"), 200);

        // Saldo insuficiente -> 422
        postJson("/api/v1/contas/transferencias", tokenMaria, java.util.Map.of(
                "contaOrigem", numMaria, "contaDestino", numJoao, "valor", 9999, "descricao", "PIX"), 422);

        // Cliente não acessa conta de outro titular -> 403; nem endpoints de gestor
        mvc.perform(get("/api/v1/contas/" + numJoao).header("Authorization", "Bearer " + tokenMaria))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/clientes").header("Authorization", "Bearer " + tokenMaria))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/contas/" + numMaria).header("Authorization", "Bearer " + tokenMaria))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(300.00));
        mvc.perform(get("/api/v1/contas/" + numJoao).header("Authorization", "Bearer " + gestor))
                .andExpect(jsonPath("$.saldo").value(200.00));

        String extrato = mvc.perform(get("/api/v1/contas/" + numMaria + "/extrato")
                        .header("Authorization", "Bearer " + tokenMaria))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode extratoPage = mapper.readTree(extrato);
        assertThat(extratoPage.get("itens")).hasSize(2);
        assertThat(extratoPage.get("totalElementos").asLong()).isEqualTo(2L);

        // Simulação pública (Tabela Price corrigida)
        mvc.perform(post("/api/v1/produtos/emprestimos/simulacao").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valorPrincipal\":1000,\"taxaJurosMensalPercentual\":5,\"parcelas\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valorParcela").value(112.83));
    }
}
