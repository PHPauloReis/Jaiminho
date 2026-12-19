# Jaiminho

Aplicativo desktop para testar APIs com Java 21, JavaFX 21 e Maven. O projeto usa módulos Java. O ponto de entrada é `br.com.jaiminho.JaiminhoApp`.

## Estrutura

- `src/main/java/br/com/jaiminho` contém a interface, os rascunhos e o cliente HTTP.
- `src/main/resources/br/com/jaiminho` contém os estilos JavaFX.
- `RequestView` lê os campos e inicia o envio. `RequestClient` monta e envia a requisição. `ResponseView` apresenta o resultado.
- `CollectionsView` controla a árvore e os diálogos de salvamento. `WorkspaceRepository` persiste coleções, pastas e requisições no SQLite, em `~/.jaiminho/workspace.db`.
- Rascunhos e respostas ficam em memória até fechar o aplicativo. O botão **Salvar** grava a configuração da requisição, com nome e destino na raiz de uma coleção ou em uma pasta.

## Desenvolvimento

- Execute com `mvn javafx:run` ou pelo método `main` no IntelliJ com JDK 21.
- Valide alterações de HTTP pelo botão **Enviar** e com uma API HTTP local de teste.
- Mantenha a rede fora da thread JavaFX e atualize os controles na thread JavaFX.
- Exiba o status, os cabeçalhos e o corpo recebidos, inclusive para respostas HTTP 4xx e 5xx.
- Use português na interface e dados fictícios nos exemplos. Evite registrar tokens de autenticação e outros dados sensíveis.
