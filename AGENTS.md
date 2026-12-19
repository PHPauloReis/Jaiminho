# Jaiminho

Aplicativo desktop para testar APIs com Java 21, JavaFX 21 e Maven. O projeto usa módulos Java. O ponto de entrada é `br.com.jaiminho.JaiminhoApp`.

## Estrutura

- `br.com.jaiminho` inicia o aplicativo JavaFX.
- `br.com.jaiminho.view` contém as telas e a sincronização dos parâmetros da URL.
- `br.com.jaiminho.client` contém o cliente HTTP.
- `br.com.jaiminho.repository` contém a persistência no SQLite.
- `br.com.jaiminho.model` contém os rascunhos, os resultados HTTP e o catálogo de coleções.
- `src/main/resources/br/com/jaiminho/view` contém os estilos JavaFX.
- `RequestView` lê os campos e inicia o envio. `RequestClient` monta e envia a requisição. `ResponseView` apresenta o resultado.
- `CollectionsView` controla a árvore e os diálogos de salvamento. `WorkspaceRepository` persiste coleções, pastas e requisições no SQLite, em `~/.jaiminho/workspace.db`.
- Rascunhos e respostas ficam em memória até fechar o aplicativo. O botão **Salvar** grava a configuração da requisição, com nome e destino na raiz de uma coleção ou em uma pasta.
- O SQLite também guarda os ambientes, suas variáveis e a seleção ativa. Resolva `{{variavel}}` ao preparar o envio e reutilize a preparação para gerar o cURL. Preserve as referências no rascunho salvo.

## Desenvolvimento

- Execute com `mvn javafx:run` ou pelo método `main` no IntelliJ com JDK 21.
- Valide alterações de HTTP pelo botão **Enviar** e com uma API HTTP local de teste.
- Mantenha a rede fora da thread JavaFX e atualize os controles na thread JavaFX.
- Exiba o status, os cabeçalhos e o corpo recebidos, inclusive para respostas HTTP 4xx e 5xx.
- Use português na interface e dados fictícios nos exemplos. Evite registrar tokens de autenticação e outros dados sensíveis.
