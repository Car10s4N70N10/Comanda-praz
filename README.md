# Comanda Prazo — versão 4.1

App Android (offline, dados salvos só no aparelho) para registrar abastecimentos **a prazo** em posto de gasolina, substituindo a comanda de papel. Um app **C.R Software**.

## Novidades da v4.1 — CR Ads

- **Banner de publicidade CR Ads** no rodapé da tela inicial, em faixa própria abaixo do cartão do site c.rsoftware News (que continua no lugar dele): busca os anúncios ativos do painel do site (`crsoftwarenews.pages.dev/sincronizacao.json`, chave do parceiro `comanda-prazo`), troca a cada ~6 segundos, selo **“PUBLICIDADE · CR ADS”** e toque abre o link do anúncio. **Sem internet ou sem anúncio ativo, o banner some** e o app funciona normal, offline como sempre.
- A v4.1 usa a **mesma assinatura definitiva** da v3/v4.0: **instale por cima** — clientes e abastecimentos são mantidos.
- Nada muda nas funções: scanner da comanda (ML Kit embarcado) e banco SQLite iguais aos da v4.0.

## Novidades da v4 — 📷 Escanear comanda

Agora dá para **fotografar a comanda de papel já preenchida** e o app lê as informações e **preenche os campos sozinho**:

1. Na tela **Novo abastecimento**, toque em **“📷 Escanear comanda”** (botão no topo do formulário).
2. Escolha **“Tirar foto”** (abre a câmera) ou **“Escolher da galeria”** (uma foto que você já tenha).
3. O app lê a comanda e tenta detectar: **placa** (se for de cliente cadastrado, ele já seleciona o cliente), **combustível**, **valor**, **litros**, **km** e **data**.
4. Aparece um resumo do que foi detectado (“Detectei: placa …, Diesel S10, R$ …, … — confira antes de lançar”). **Nada é salvo sozinho:** você confere os campos, corrige o que precisar e toca em **“Lançar no fiado”** como sempre.
5. Se a foto estiver ruim, o app avisa: “Não consegui ler a comanda. Tente de novo, mais de perto e com boa luz.”

**Dicas para a leitura funcionar bem:**
- Fotografe **de perto**, com a comanda **reta** e ocupando quase toda a foto.
- Use **boa luz** (evite sombra da mão e reflexo do sol na folha).
- Segure firme para a foto não sair tremida.

**Limite honesto:** a leitura (OCR) funciona **100% no aparelho, sem internet**, e lê muito bem texto **impresso** e **letra de forma** legível. **Letra cursiva ou muito corrida ele erra bastante** — nesses casos ele preenche o que conseguiu e você completa/corrigir na tela antes de lançar. Por isso a conferência antes de salvar é parte do fluxo.

> O APK da v4 ficou maior (**≈ 46,6 MB**) porque o leitor de texto vai **embarcado** no app — é o preço para funcionar offline, sem depender de download nem da Play Store.

## ✅ Instalar a v4.1 é simples

A v4.1 usa a **mesma assinatura definitiva** da v3/v4.0 (a chave fica dentro do projeto, em `keystore/`). É só **instalar por cima da v4.0** — **clientes e abastecimentos são mantidos**, sem precisar desinstalar nada.

## Novidades da v3 (continuam na v4)

- **Ícone: bomba de combustível** branca sobre fundo laranja.
- **Marca C.R Software dentro do app:** tela **Sobre** (link “Sobre • C.R Software” no rodapé da tela inicial) com marca, **e-mail de contato clicável** e **site clicável**.
- **Anúncio do site c.rsoftware News:** cartão na tela inicial (e na tela Sobre) — **“c.rsoftware News — Notícias de Xambioá, São Geraldo do Araguaia e região”**, endereço **crsoftwarenews.pages.dev** visível; tocando, abre **https://crsoftwarenews.pages.dev** no navegador.
- **Contato:** e-mail **unbrellagames@gmail.com** (tocar abre o app de e-mail já endereçado).

## O que o app faz

- **Tela inicial:** **TOTAL A RECEBER** em destaque, quantos clientes estão devendo, total de hoje, botões grandes de **Novo abastecimento** e **Cadastrar cliente**, busca e a **lista de clientes na própria tela** — com a placa desenhada igual plaquinha de veículo e o status **✓ Em dia** (verde) ou o **valor pendente** (laranja). No rodapé: histórico geral, compartilhar resumo do dia, o anúncio do site e o link do Sobre.
- **Clientes (cadastro único):** nome, placa, modelo do caminhão, combustível usual (Diesel S10, Diesel S500/comum, Gasolina comum, Gasolina aditivada, Etanol, Arla 32), telefone e observação (ex.: “paga toda sexta”).
- **Novo abastecimento rápido:** busque o cliente por **placa, nome ou caminhão** — ou **escaneie a comanda de papel** (novidade da v4). Placa, modelo e combustível já vêm preenchidos; você digita/confere **valor, litros e km**, confere a **data e hora** (editável) e toca em **“Lançar no fiado”**. O registro nasce como **pendente (a prazo)**.
- **Detalhe do cliente:** toque em um cliente para ver dados, observação, quanto ele deve, o histórico dele, lançar novo abastecimento já com ele selecionado, editar/excluir e compartilhar o resumo dele.
- **Histórico:** geral e por cliente, com data, combustível, litros, valor, km e status. Tocando em um registro dá para **marcar como pago/pendente, editar, excluir** ou **compartilhar o resumo do cliente**.
- **Resumos compartilháveis:** texto pronto das pendências de um cliente ou dos abastecimentos do dia, enviado pelo compartilhamento padrão do Android (WhatsApp etc.).
- **Sobre / C.R Software:** marca, versão, e-mail de contato clicável (**unbrellagames@gmail.com**) e site clicável (**https://crsoftwarenews.pages.dev**).

## Como instalar o APK no celular

1. Envie o arquivo `comanda-prazo-v4-1.apk` para o celular (WhatsApp, cabo USB, e-mail etc.).
2. No celular, toque no arquivo para instalar.
3. Se o Android pedir, autorize **“Instalar apps desconhecidos”** para o app que você usou para abrir o arquivo (Arquivos, WhatsApp etc.) — isso é normal para APK instalado fora da Play Store (APK de teste/debug).
4. Toque em **Instalar** e depois em **Abrir**.

> **Tem a v4.0 (ou a v3) instalada?** Instale a v4.1 **por cima** — seus clientes e abastecimentos continuam lá.

## Como abrir o projeto no Android Studio

1. Descompacte `comanda-prazo-projeto.zip` no seu PC.
2. Abra o **Android Studio** → **Open** → selecione a pasta do projeto (`comanda-prazo`).
3. Aguarde o Android Studio baixar o Gradle e as dependências (precisa de internet nessa primeira vez — agora inclui o **ML Kit** do scanner) e sincronizar (`Sync Project with Gradle Files`).
4. Conecte o celular com **Depuração USB** ativada (ou crie um emulador) e clique em **Run ▶** para instalar e testar.

- Package: `com.comandaprazo.app` · versionName 4.1 (versionCode 5) · minSdk 26 (Android 8+) · targetSdk 34
- Linguagem: Kotlin, telas em Views (XML) e banco local SQLite (versão 2 do banco, sem mudança nesta versão).
- **Scanner:** ML Kit Text Recognition com modelo **embarcado** (`com.google.mlkit:text-recognition`), leitura offline no aparelho; câmera e galeria são abertas pelos apps do sistema (o app **não pede permissão de câmera**). A extração dos campos fica em `ComandaParser.kt` (classe pura, com testes em `app/src/test/`).
- **Assinatura:** o projeto usa a chave fixa em `keystore/comanda-prazo.keystore` (configurada no `app/build.gradle`), então qualquer build — aqui ou no seu Android Studio — sai com a mesma assinatura da v3/v4.

## Estrutura rápida

- `app/src/main/java/com/comandaprazo/app/` — código (telas: `MainActivity`, `ClienteDetalheActivity`, `ClientesActivity`, `ClienteFormActivity`, `NovoAbastecimentoActivity` — com o scanner —, `HistoricoActivity`, `SobreActivity`; banco: `DbHelper.kt`; extrator do scanner: `ComandaParser.kt`; links da marca: `Util.kt`)
- `app/src/test/java/com/comandaprazo/app/ComandaParserTest.kt` — testes do extrator de campos da comanda
- `app/src/main/res/layout/` e `app/src/main/res/drawable/` — layouts e o visual (cartões, botões, plaquinha, cartão-anúncio do site)
- `app/src/main/res/mipmap-anydpi-v26/` + `drawable/ic_launcher_*` — ícone da bomba de combustível (adaptativo) e PNGs em `mipmap-*dpi/`
- `keystore/` — chave de assinatura fixa do app (não apague, ou as próximas versões não instalam por cima)
