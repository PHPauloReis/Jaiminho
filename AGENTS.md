# Jaiminho

Cliente desktop para testar APIs HTTP e HTTPS, desenvolvido com Java 21, JavaFX 21, Maven e SQLite. O módulo Java é `br.com.jaiminho` e o ponto de entrada é `br.com.jaiminho.JaiminhoApp`.

## Estrutura

- `br.com.jaiminho` contém a inicialização JavaFX e a abertura do banco local.
- `br.com.jaiminho.view` contém a interface. `RequestView` coordena a edição e o envio. `QueryParameters` sincroniza a URL com a tabela de parâmetros. `CollectionsView` gerencia a árvore e seus diálogos, `EnvironmentsView` gerencia os ambientes, `ResponseView` exibe os resultados e `ResponseDetails` exibe os modais de status e tempo. `CurlView` apresenta o comando cURL.
- `br.com.jaiminho.client` prepara requisições com `RequestVariables`, envia pelo cliente HTTP do JDK em `RequestClient` e exporta o comando com `CurlCommand`.
- `br.com.jaiminho.model` reúne rascunhos, resultados HTTP, ambientes e o catálogo da árvore lateral.
- `br.com.jaiminho.repository.WorkspaceRepository` cria o esquema e persiste os dados no SQLite em `~/.jaiminho/workspace.db`.
- `src/main/resources/br/com/jaiminho/view/request.css` contém os estilos JavaFX.

## Funcionalidades e regras

### Requisições

- O editor aceita método, URL, parâmetros de consulta, cabeçalhos, corpo textual e autenticação Bearer. **Enviar**, **Enter** no campo da URL e **Ctrl+Enter** disparam a requisição.
- No editor do corpo, JSON recebe destaque de sintaxe. **Tab** indenta, **Shift+Tab** recua, **Enter** quebra a linha com indentação e **Shift+Enter** abre uma linha abaixo sem dividir a atual.
- A URL e a tabela de parâmetros se atualizam nos dois sentidos. Parâmetros desmarcados continuam na tabela e saem da URL. Cabeçalhos desmarcados ficam fora do envio.
- **Nova** ou **Ctrl+N** abre uma requisição em branco e pede confirmação antes de substituir um rascunho com alterações. **Salvar** ou **Ctrl+S** abre o diálogo para gravar a configuração com nome e destino na raiz de uma coleção ou em uma pasta. Rascunhos e resultados ainda sem salvamento ficam em memória.

### Coleções e respostas salvas

- A árvore lateral filtra itens e organiza requisições em coleções e pastas aninhadas. O divisor permite ajustar a largura da barra lateral. Coleções, pastas e requisições salvas podem ser renomeadas com duplo clique no nome ou pelo menu de contexto. O mesmo menu oferece exclusão com confirmação.
- **Salvar resposta** pede um nome e só fica disponível após receber uma resposta de uma requisição que já esteja salva em uma coleção. O SQLite guarda o corpo textual, o status HTTP, os cabeçalhos e as medições disponíveis. Cada resposta salva aparece sob a requisição de origem e pode ser reaberta pela árvore sem repetir o envio.
- Uma resposta salva pode ser excluída pelo próprio menu de contexto. A exclusão de uma requisição remove suas respostas em cascata no banco, junto com os cabeçalhos e as medições vinculadas. Excluir coleções ou pastas também remove suas requisições descendentes.

### Ambientes, variáveis e cURL

- O SQLite guarda os ambientes, suas variáveis e a seleção ativa. A interface permite criar e editar ambientes e trocar a seleção na barra superior.
- A sintaxe `{{variavel}}` funciona na URL, nos nomes e valores dos parâmetros e cabeçalhos, no corpo e no token Bearer. O campo da URL destaca as referências definidas e as ausentes. Preserve as referências na configuração salva e resolva seus valores ao preparar a requisição. Uma variável ausente interrompe a preparação.
- O painel cURL fica à direita e usa a mesma preparação do envio. Ele oferece destaque de sintaxe, visualização em texto e cópia do comando para Bash com os valores resolvidos, inclusive a autenticação configurada.

### Visualização da resposta

- Exiba status, duração, corpo, cabeçalhos e cookies recebidos, inclusive em respostas HTTP 4xx e 5xx. O corpo tem busca e cópia. Respostas JSON podem ser exibidas com destaque de sintaxe ou em texto original. A tabela de cabeçalhos permite copiar a chave e o valor.
- Um clique no status abre a descrição do código HTTP. Um clique na duração abre os tempos de preparação, envio até os cabeçalhos e recebimento do corpo. A etapa de envio agrupa conexão e espera pelo servidor. Respostas salvas antes do detalhamento apresentam o tempo total registrado.

## Desenvolvimento

- Execute na raiz com `mvn javafx:run` ou pelo método `main` no IntelliJ com JDK 21.
- Valide alterações de HTTP pelo botão **Enviar** com uma API HTTP local de teste. Use um banco de teste ao validar persistência e exclusões.
- Mantenha a rede fora da thread JavaFX e atualize os controles na thread JavaFX.
- Use português na interface e dados fictícios nos exemplos. Evite registrar tokens de autenticação e outros dados sensíveis.
