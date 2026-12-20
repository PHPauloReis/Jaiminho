# Jaiminho

Cliente de APIs desktop em Java 21 e JavaFX 21. A tela de requisição envia chamadas HTTP e HTTPS usando o cliente HTTP do JDK.

![Tela do Jaiminho com uma requisição GET e a resposta JSON](docs/images/jaiminho.png)

## Executar

Com um JDK 21 e Maven 3.9 disponíveis, execute na raiz do projeto:

```sh
mvn javafx:run
```

No IntelliJ IDEA, abra o projeto Maven, selecione o JDK 21 e use **Run** no método `main` da classe `br.com.jaiminho.JaiminhoApp`. Se o projeto já estiver aberto, use **Reload All Maven Projects** para o IntelliJ reconhecer o módulo Java. Você também pode executar o objetivo `javafx:run` na janela do Maven. Ambos abrem o aplicativo em uma janela do sistema operacional.

## Tela de requisição

- Para testar, informe a URL da sua API, inclusive em `localhost`, e clique em **Enviar**. O editor começa com uma requisição em branco.
- Edite método, URL, parâmetros, cabeçalhos, autenticação e corpo. Os rascunhos ficam em memória durante a execução.
- A URL e a aba **Parâmetros** são sincronizadas. Parâmetros desmarcados ficam na tabela e saem da URL.
- Use **Enviar**, **Enter** no campo da URL ou **Ctrl+Enter** para executar a requisição. A resposta inclui código HTTP, duração da chamada, corpo textual com busca, cabeçalhos e cookies recebidos. Se o servidor devolver um redirecionamento, o painel exibe o código e o cabeçalho `Location`.

## Coleções

- Use **+ Coleção** para criar uma coleção e **+ Pasta** para criar pastas na raiz ou dentro de outra pasta.
- Edite a requisição e clique em **Salvar**. Preencha o nome e escolha a coleção ou pasta de destino. Para reabrir a requisição, selecione-a na árvore lateral.
- Dê um duplo clique no nome de uma coleção, pasta ou requisição salva para editar o nome. O menu do botão direito também oferece **Renomear** e **Excluir**. Ao excluir uma coleção ou pasta, a confirmação informa quantos itens internos serão removidos.
- As coleções, pastas e requisições salvas ficam em `~/.jaiminho/workspace.db`. A configuração salva inclui método, URL, parâmetros, cabeçalhos, autenticação e corpo.
- Após executar uma requisição salva em uma coleção, clique em **Salvar resposta** e informe um nome. O resultado fica no SQLite e pode ser reaberto abaixo da requisição na árvore lateral. Para salvar o resultado de um rascunho, salve primeiro a requisição em uma coleção.

## Ambientes e cURL

- Em **Ambientes**, crie um ambiente, adicione variáveis e selecione-o na barra superior. Os ambientes e a seleção ficam no SQLite local.
- Use `{{baseUrl}}/usuarios` na URL e, por exemplo, `{{token}}` na autorização Bearer. As referências também funcionam nos nomes e valores dos parâmetros e cabeçalhos e no corpo. O envio exige que as variáveis usadas estejam definidas no ambiente ativo.
- Clique em **cURL** para abrir o painel à direita. **Copiar** entrega um comando para Bash com os valores do ambiente ativo, incluindo valores de autenticação da requisição.
