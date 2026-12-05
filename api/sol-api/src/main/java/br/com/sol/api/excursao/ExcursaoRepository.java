package br.com.sol.api.excursao;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Acesso à tabela de excursões. O Spring Data gera o SQL, sempre com parâmetros:
 * o que a pessoa digita nunca vira parte do comando SQL.
 */
public interface ExcursaoRepository extends JpaRepository<Excursao, String>, JpaSpecificationExecutor<Excursao> {

    /** Lista com filtros, já trazendo o roteiro na mesma consulta (sem uma consulta por excursão). */
    @Override
    @EntityGraph(attributePaths = "roteiro")
    List<Excursao> findAll(Specification<Excursao> filtro, Sort ordem);

    @EntityGraph(attributePaths = "roteiro")
    Optional<Excursao> findByIdAndAtivaTrue(String id);
}
