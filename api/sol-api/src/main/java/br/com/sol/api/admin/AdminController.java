package br.com.sol.api.admin;

import br.com.sol.api.excursao.ExcursaoAdmin;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Área da Solange. Só o login é aberto; o resto exige o token JWT
 * (regra em SegurancaConfig: /api/admin/** precisa do papel "admin").
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService servico;

    public AdminController(AdminService servico) {
        this.servico = servico;
    }

    /** POST /api/admin/login  { usuario, senha }  ->  { token, expiraEm, usuario } */
    @PostMapping("/login")
    public LoginResposta login(@RequestBody(required = false) LoginPedido p, HttpServletRequest pedido) {
        return servico.login(p, pedido.getRemoteAddr());
    }

    /** POST /api/admin/senha  { senhaAtual, novaSenha }  ->  token novo */
    @PostMapping("/senha")
    public LoginResposta trocarSenha(@RequestBody(required = false) TrocaSenhaPedido p, Authentication quem) {
        return servico.trocarSenha(quem.getName(), p);
    }

    /** GET /api/admin/excursoes  ->  visão completa, com dados internos */
    @GetMapping("/excursoes")
    public List<ExcursaoAdmin> listar() {
        return servico.listar();
    }

    /** PATCH /api/admin/excursoes/warner  { "vagasTotais": 50, "vagasReservadas": 47 } */
    @PatchMapping("/excursoes/{id}")
    public ExcursaoAdmin editar(@PathVariable String id, @RequestBody(required = false) JsonNode corpo, Authentication quem) {
        return servico.editar(id, corpo, quem.getName());
    }
}
