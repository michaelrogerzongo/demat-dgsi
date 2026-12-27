package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CatalogueService {

    @Autowired
    private ProcedureRepository procedureRepository;

    @Autowired
    private ProcedureVersionRepository procedureVersionRepository;

    @Autowired
    private OperationRepository operationRepository;

    @Autowired
    private ChampRepository champRepository;

    @Cacheable("procedures")
    public Procedure findProcedureByCode(String code) {
        return procedureRepository.findByCode(code);
    }

    @Cacheable("procedureVersions")
    public List<ProcedureVersion> findVersionsByProcedure(String codeProcedure) {
        Procedure proc = procedureRepository.findByCode(codeProcedure);
        if (proc == null) return null;
        return procedureVersionRepository.findByProcedureOrderByVersionNumero(proc).stream()
                .filter(v -> v.getStatut() != StatutVersion.BROUILLON)
                .collect(Collectors.toList());
    }

    @Cacheable("operationsByVersion")
    public List<Operation> findOperationsByVersion(Integer versionNumero, String codeProcedure) {
        ProcedureVersion version = procedureVersionRepository.findByProcedureAndVersionNumero(
                procedureRepository.findByCode(codeProcedure), versionNumero);
        // Un brouillon n'est lisible que par l'administration.
        if (version == null || version.getStatut() == StatutVersion.BROUILLON) return null;
        return operationRepository.findByProcedureVersionOrderByOrdre(version);
    }

    @Cacheable("champsByOperation")
    public List<Champ> findChampsByOperation(Integer versionNumero, String codeProcedure) {
        List<Operation> ops = findOperationsByVersion(versionNumero, codeProcedure);
        if (ops == null) return null;
        return ops.stream()
                .flatMap(op -> champRepository.findByOperationOrderByOrdre(op).stream())
                .collect(Collectors.toList());
    }

    public Optional<Procedure> getProcedureOptional(String code) {
        return Optional.ofNullable(procedureRepository.findByCode(code));
    }

    public List<Procedure> findAllProcedures() {
        return procedureRepository.findAll();
    }
}