# Estoque +

Aplicativo Android para controle de produtos, estoque e movimentações.

## Escaneamento e movimentação

Na tela inicial, toque em **Escanear produto** e escolha **Entrada +1** ou **Saída -1**. Cada bipagem de um produto cadastrado atualiza o estoque e registra a movimentação; a saída é bloqueada se não houver unidade disponível. A tela permanece aberta para leituras seguintes. Para bipar a mesma unidade novamente, retire o código do campo da câmera e apresente-o outra vez.

A câmera pede permissão na primeira utilização. Leitores USB/Bluetooth que funcionam como teclado podem ser usados no campo de entrada da tela de escaneamento. Para cadastrar um código não localizado, o app tenta consultar Open Food Facts, Open Products Facts, Open Beauty Facts e Open Pet Food Facts quando há conexão; o formulário existente abre com nome, marca, descrição, categoria e imagem encontrados para revisão. Código, categoria e nome podem ser preenchidos manualmente. Custo, venda e quantidade inicial continuam sendo informados pelo usuário. A consulta depende de o produto e seus dados estarem cadastrados nesses catálogos públicos.

No cadastro ou edição de produto, o botão **Ler** continua preenchendo o código sem movimentar o estoque. Depois de salvo, o código também pode ser localizado pela busca.

## Prévia para portfólio

A prévia web estará em [dreamxvp.github.io/DOC-ESTOQUE-](https://dreamxvp.github.io/DOC-ESTOQUE-/) após a ativação inicial em **Settings > Pages > Build and deployment > Source: GitHub Actions**. Em seguida, execute **Actions > Publicar prévia web > Run workflow** uma vez; depois disso, alterações em `docs/` serão publicadas automaticamente.

Para gerar o APK no Windows:

```powershell
.\gradlew.bat :app:assemblePortfolioDebug
```

O [APK de demonstração pode ser baixado diretamente do GitHub](https://github.com/DREAMxVP/DOC-ESTOQUE-/raw/refs/heads/main/docs/estoque-mais-portfolio.apk?download=1).

O arquivo gerado fica em `app/build/outputs/apk/portfolio/debug/app-portfolio-debug.apk`. Para atualizar o download do site, copie o APK gerado para `docs/estoque-mais-portfolio.apk` antes de enviar as alterações. No Android, pode ser necessário autorizar a instalação de aplicativos baixados.

## Limite da demonstração

O modo somente leitura é uma limitação da interface do APK de portfólio, não uma proteção de segurança. Como o código-fonte também está no repositório, os recursos da edição completa continuam visíveis no código. Não use essa variante para proteger dados ou regras de negócio.

## Contato

ams.macenasilva@gmail.com