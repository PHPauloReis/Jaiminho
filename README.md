# Jaiminho

Cliente de APIs desktop em Java 21 e JavaFX 21. A tela de requisição envia chamadas HTTP e HTTPS usando o cliente HTTP do JDK.

## Executar

Com um JDK 21 e Maven 3.9 disponíveis, execute na raiz do projeto:

```sh
mvn javafx:run
```

No IntelliJ IDEA, abra o projeto Maven, selecione o JDK 21 e use **Run** no método `main` da classe `br.com.jaiminho.JaiminhoApp`. Se o projeto já estiver aberto, use **Reload All Maven Projects** para o IntelliJ reconhecer o módulo Java. Você também pode executar o objetivo `javafx:run` na janela do Maven. Ambos abrem o aplicativo em uma janela do sistema operacional.

## Tela de requisição

- Para testar, selecione **Listar usuários** e clique em **Enviar**. O exemplo usa `GET https://jsonplaceholder.typicode.com/users` e precisa de acesso à internet. Use **Nova** ou altere a URL para testar sua própria API, inclusive em `localhost`.
- Edite método, URL, parâmetros, cabeçalhos, autenticação e corpo. Os rascunhos ficam em memória durante a execução.
- A URL e a aba **Parâmetros** são sincronizadas. Parâmetros desmarcados ficam na tabela e saem da URL.
- Use **Enviar**, **Enter** no campo da URL ou **Ctrl+Enter** para executar a requisição. A resposta inclui código HTTP, duração da chamada, corpo textual com busca, cabeçalhos e cookies recebidos. Se o servidor devolver um redirecionamento, o painel exibe o código e o cabeçalho `Location`.
- O driver JDBC do SQLite está declarado no Maven. A criação do banco e a persistência entram em etapas futuras.
