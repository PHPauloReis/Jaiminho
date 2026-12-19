# Jaiminho

Cliente de APIs desktop em Java 21 e JavaFX 21. A primeira versão apresenta a tela de requisição com dados de demonstração.

## Executar

Com um JDK 21 e Maven 3.9 disponíveis, execute na raiz do projeto:

```sh
mvn javafx:run
```

No IntelliJ IDEA, abra o projeto Maven, selecione o JDK 21 e use **Run** no método `main` da classe `br.com.jaiminho.JaiminhoApp`. Se o projeto já estiver aberto, use **Reload All Maven Projects** para o IntelliJ reconhecer o módulo Java. Você também pode executar o objetivo `javafx:run` na janela do Maven. Ambos abrem o aplicativo em uma janela do sistema operacional.

## Tela de requisição

- Escolha uma requisição de exemplo na lateral ou abra um rascunho com **Nova**.
- Edite método, URL, parâmetros, cabeçalhos, autenticação e corpo. Os rascunhos ficam em memória durante a execução.
- Use **Enviar** ou **Ctrl+Enter** para simular uma resposta. A área de resposta exibe corpo, cabeçalhos, cookies e busca de texto.
- O driver JDBC do SQLite está declarado no Maven. A criação do banco, a persistência e o envio HTTP entram em etapas futuras.
