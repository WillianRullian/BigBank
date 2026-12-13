package com.bigbank.infrastructure.persistence;

import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.conta.ContaPoupanca;
import com.bigbank.domain.model.conta.TipoTransacao;
import com.bigbank.domain.model.conta.Transacao;
import com.bigbank.domain.model.produto.CartaoCredito;
import com.bigbank.domain.model.produto.Emprestimo;
import com.bigbank.domain.model.produto.Investimento;
import com.bigbank.domain.model.produto.Seguro;
import com.bigbank.domain.model.usuario.Cliente;
import com.bigbank.domain.model.usuario.Gestor;
import com.bigbank.domain.valueobject.Cpf;
import com.bigbank.domain.valueobject.Dinheiro;
import com.bigbank.domain.valueobject.Email;
import com.bigbank.domain.valueobject.TaxaPercentual;
import com.bigbank.infrastructure.persistence.adapter.ClienteRepositoryAdapter;
import com.bigbank.infrastructure.persistence.adapter.ContaRepositoryAdapter;
import com.bigbank.infrastructure.persistence.adapter.GestorRepositoryAdapter;
import com.bigbank.infrastructure.persistence.adapter.ProdutoRepositoryAdapter;
import com.bigbank.infrastructure.persistence.adapter.TransacaoRepositoryAdapter;
import com.bigbank.infrastructure.security.BcryptPasswordHasher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@Import({
        ClienteRepositoryAdapter.class,
        GestorRepositoryAdapter.class,
        ContaRepositoryAdapter.class,
        TransacaoRepositoryAdapter.class,
        ProdutoRepositoryAdapter.class,
        BcryptPasswordHasher.class
})
@DisplayName("Persistência SQL + Flyway (H2 PostgreSQL Mode)")
class JpaPersistenceIntegrationTest {

    @Autowired
    private ClienteRepositoryAdapter clienteRepository;
    @Autowired
    private GestorRepositoryAdapter gestorRepository;
    @Autowired
    private ContaRepositoryAdapter contaRepository;
    @Autowired
    private TransacaoRepositoryAdapter transacaoRepository;
    @Autowired
    private ProdutoRepositoryAdapter produtoRepository;
    @Autowired
    private BcryptPasswordHasher passwordHasher;

    @Test
    @DisplayName("deve persistir e recuperar clientes, gestores, contas, ledger de transações e produtos")
    void devePersistirERecuperarTodosAgregados() {
        String hashCliente = passwordHasher.hash("SenhaSegura123");
        assertThat(passwordHasher.matches("SenhaSegura123", hashCliente)).isTrue();

        Cliente cliente = Cliente.criar(
                "Maria Silva", new Cpf("52998224725"), LocalDate.of(1992, 5, 10),
                "Av. Central, 100", "(77) 99988-7766", new Email("maria@bigbank.com"), hashCliente
        );
        clienteRepository.salvar(cliente);
        assertThat(clienteRepository.buscarPorCpf(new Cpf("52998224725"))).isPresent();
        assertThat(clienteRepository.existePorEmail(new Email("maria@bigbank.com"))).isTrue();

        Gestor gestor = Gestor.criar("MAT-01", "Admin Banco", "gestor.admin", passwordHasher.hash("GestorForte1"));
        gestorRepository.salvar(gestor);
        assertThat(gestorRepository.buscarPorLogin("gestor.admin")).isPresent();

        long num1 = contaRepository.proximoNumeroConta();
        long num2 = contaRepository.proximoNumeroConta();
        assertThat(num2).isEqualTo(num1 + 1);

        Instant t0 = Instant.parse("2026-04-01T10:00:00Z");
        Instant t1 = Instant.parse("2026-04-01T11:00:00Z");
        Instant t2 = Instant.parse("2026-04-02T12:00:00Z");

        ContaCorrente cc = ContaCorrente.abrir(num1, cliente.getId(), Dinheiro.de("500.00"), Dinheiro.de("20.00"), t0);
        cc.depositar(Dinheiro.de("1000.00"), t1);
        cc.sacar(Dinheiro.de("100.00"), t2);
        contaRepository.salvar(cc);
        assertThat(cc.getTransacoesPendentes()).isEmpty();

        ContaPoupanca cp = ContaPoupanca.abrir(num2, cliente.getId(), TaxaPercentual.dePercentual(new BigDecimal("0.5")), 15, t0);
        contaRepository.salvar(cp);

        List<Transacao> todas = transacaoRepository.listarPorConta(num1, null, null, null);
        assertThat(todas).hasSize(3);

        List<Transacao> apenasSaques = transacaoRepository.listarPorConta(
                num1, Instant.parse("2026-04-02T00:00:00Z"), null, TipoTransacao.SAQUE
        );
        assertThat(apenasSaques).hasSize(1);
        assertThat(apenasSaques.getFirst().valor()).isEqualTo(Dinheiro.de("100.00"));

        CartaoCredito cartao = CartaoCredito.contratar(cliente.getId(), YearMonth.of(2030, 12), Dinheiro.de("3000.00"));
        Emprestimo emprestimo = Emprestimo.contratar(cliente.getId(), Dinheiro.de("1000.00"), TaxaPercentual.dePercentual(new BigDecimal("5")), 12);
        Investimento investimento = Investimento.contratar(cliente.getId(), "CDB 110%", Dinheiro.de("5000.00"), TaxaPercentual.dePercentual(new BigDecimal("1")));
        Seguro seguro = Seguro.contratar(cliente.getId(), "Vida", Dinheiro.de("75.00"), Dinheiro.de("100000.00"));

        produtoRepository.salvar(cartao);
        produtoRepository.salvar(emprestimo);
        produtoRepository.salvar(investimento);
        produtoRepository.salvar(seguro);

        assertThat(produtoRepository.listarPorCliente(cliente.getId())).hasSize(4);
        assertThat(produtoRepository.buscarPorId(emprestimo.getId())).containsInstanceOf(Emprestimo.class);
    }
}
