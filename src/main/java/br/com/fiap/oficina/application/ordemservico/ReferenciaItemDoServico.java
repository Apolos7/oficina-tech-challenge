package br.com.fiap.oficina.application.ordemservico;

import java.util.UUID;

public record ReferenciaItemDoServico(UUID ordemDeServicoId, UUID itemEstoqueId) { }
