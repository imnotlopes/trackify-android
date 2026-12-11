# Trackify Android

App do [Trackify](https://github.com/imnotlopes/trackify): abre o seu painel e recebe o aviso de venda pelo Firebase Cloud Messaging, com som de venda, mesmo com a tela bloqueada.

- O aparelho se cadastra sozinho depois do login no painel.
- O botão "Atualizar app" (no painel, aba Notificações, e na faixa do topo quando há versão nova) baixa o APK novo do seu Trackify e abre o instalador do Android. Antes de instalar, o app confere que o APK foi assinado com a mesma chave do app instalado.
- Cada push na `main` gera o APK no GitHub Actions, publica em Releases e manda o APK para o seu Trackify (`/app/enviar`).

## Antes de começar

Instale e publique o [Trackify](https://github.com/imnotlopes/trackify) na sua Cloudflare, incluindo a parte "App Android" do README dele (Firebase e chave de envio).

## Configuração (uma vez)

Faça um fork deste repositório (ou copie para um repositório seu) e configure em **Settings, Secrets and variables, Actions**:

### Variáveis (aba Variables)

| Nome | O que é |
|---|---|
| `TRACKIFY_URL` | Endereço do seu Trackify, ex.: `https://trackify.suaconta.workers.dev` |
| `TRACKIFY_APP_ID` | Opcional. Id do app no Android (padrão `app.trackify`). Precisa ser o mesmo cadastrado no Firebase. |

### Segredos (aba Secrets)

1. **`GOOGLE_SERVICES_JSON`**: no [Firebase](https://console.firebase.google.com), no mesmo projeto usado pelo Worker, adicione um app Android com o id `app.trackify` (ou o seu `TRACKIFY_APP_ID`), baixe o `google-services.json` e cole o conteúdo inteiro.
2. **`KEYSTORE_BASE64`** e **`KEYSTORE_SENHA`**: a chave que assina o app. Gere uma vez e guarde uma cópia em lugar seguro: sem ela, as próximas versões não instalam por cima.
   ```
   keytool -genkeypair -v -keystore trackify.jks -alias trackify -keyalg RSA -keysize 2048 -validity 10000
   ```
   Depois transforme o arquivo em texto e cole em `KEYSTORE_BASE64` (no Windows: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("trackify.jks"))` no PowerShell; no Linux e no Mac: `base64 -w0 trackify.jks`). Em `KEYSTORE_SENHA`, a senha que você escolheu. Se usar outro alias, crie a variável `TRACKIFY_KEY_ALIAS`.
3. **`APP_ENVIO`**: a mesma chave de envio guardada no Worker (`npx wrangler secret put APP_ENVIO`).

Pronto: cada push na `main` gera o APK. A primeira instalação é pelo endereço `https://<seu-trackify>/app/baixar` no navegador do celular; as seguintes, pelo botão "Atualizar app".

## Compilar no computador

Com o Android Studio, ou com Gradle 8.9 e Java 17:

```
gradle assembleRelease -Ptrackify.url=https://trackify.suaconta.workers.dev
```

Coloque o seu `google-services.json` em `app/`. Sem a chave de assinatura, o APK sai com a chave de debug, só para testar.

## Trocar o som

O som fica em `app/src/main/res/raw/venda.mp3`. O Android guarda o som no canal de notificação: para um som novo em aparelhos que já têm o app, troque também o ID do canal em `Canal.kt`, no `AndroidManifest.xml` e no Worker (`src/push.js`, `channel_id`).

## Licença

MIT
