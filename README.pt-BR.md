<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="96" alt="Ícone do Enclosed">

# Enclosed

**Um bloqueador de apps para Android livre, privado e difícil de burlar.**

[English](README.md) · [Privacidade](PRIVACY.md) · [Como contribuir](CONTRIBUTING.md) · [Licença: GPL-3.0](LICENSE)

</div>

O Enclosed bloqueia os apps (e sites) que roubam seu tempo combinando **limite diário de tempo**, **limite de
aberturas** e **períodos de bloqueio** — com sessões de foco, o modo "Fique Fora do Celular", estatísticas de uso e
um **Modo Rígido** feito para não ser desligado num impulso.

- 🔒 **Nada sai do aparelho.** Sem permissão de Internet, sem anúncios, sem rastreamento, sem conta.
- 📱 **Android 7.0 ou mais novo**: celulares, tablets, dobráveis e telas na horizontal.
- 🌍 **10 idiomas:** English, Português, Español, 中文（简体）, हिन्दी, Français, العربية, বাংলা, Русский, اردو.
- 🌑 Interface Material 3 em preto profundo (AMOLED), com as cores do sistema (Android 12+).

## Capturas de tela

<table>
<tr>
<td align="center"><img src="docs/screenshots/01-home.png" width="200" alt="Tela inicial"><br><sub>Início: status da proteção, regras e foco</sub></td>
<td align="center"><img src="docs/screenshots/02-statistics.png" width="200" alt="Tela de estatísticas"><br><sub>Estatísticas: hoje e últimos 7 dias</sub></td>
<td align="center"><img src="docs/screenshots/03-statistics-details.png" width="200" alt="Detalhes das estatísticas"><br><sub>Objetivos de uso, meta e apps mais usados</sub></td>
<td align="center"><img src="docs/screenshots/04-strict-mode.png" width="200" alt="Tela do Modo Rígido"><br><sub>Modo Rígido, com escolha de duração</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/05-usage-purposes.png" width="200" alt="Tela de objetivos de uso"><br><sub>Objetivos de uso: o que fazer ao abrir os apps</sub></td>
<td align="center"><img src="docs/screenshots/06-blocking-period.png" width="200" alt="Tela de bloqueio"><br><sub>Tela de bloqueio quando uma regra está ativa</sub></td>
<td align="center"><img src="docs/screenshots/07-stay-off-phone.png" width="200" alt="Tela Fique Fora do Celular"><br><sub>Fique Fora do Celular, com cronômetro fixo</sub></td>
<td></td>
</tr>
</table>

## Recursos

| | |
|---|---|
| **Regras** | Agrupe apps (ex.: redes sociais) com limite diário de tempo (*somado* ou *por app*), **limite de aberturas** por dia e/ou **períodos de bloqueio** (podem atravessar a meia-noite). O que vier primeiro bloqueia. |
| **Sites** | Cada regra bloqueia também os sites dos seus apps (instagram.com, youtube.com, tiktok.com…) e qualquer endereço que você adicionar, no Chrome, Firefox, Edge, Brave, Opera, Samsung Internet, DuckDuckGo e Vivaldi. O tempo nesses sites conta no limite. |
| **Pausa antes de abrir** | Tela de respiração com contagem regressiva (5–30 s) antes de o app abrir — continue ou desista. |
| **Objetivos de uso** | Pergunta "o que você vai fazer?" ao abrir apps como ChatGPT ou YouTube e mostra o tempo separado em estudando, trabalhando, passando o tempo… O tempo produtivo pode ficar fora da meta diária. |
| **Foco agora** | Bloqueia na hora os apps escolhidos por quanto tempo quiser, também pelo bloco das Configurações rápidas. |
| **Fique Fora do Celular** | Trava o celular inteiro por um tempo, menos chamadas e até 3 apps, com cronômetro fixo na tela e economia de bateria opcional. |
| **Estatísticas** | Tempo de tela (só com a tela ligada e desbloqueada), desbloqueios, bloqueios, gráfico de 7 dias, apps mais usados, tempo em janela flutuante, meta diária e sequência. |
| **Notificações escondidas** | Notificações de apps bloqueados são adiadas e voltam quando o bloqueio termina. |
| **Modo Rígido** | Pelo prazo que você escolher, as regras só ficam mais restritas e toda tela de Configurações que poderia desligar o Enclosed é fechada na hora. Mexer no relógio não adianta. |
| **Device Owner (opcional)** | Apps bloqueados ficam suspensos pelo próprio Android; modo de segurança, desinstalação, mudança de data/hora e depuração USB ficam bloqueados durante o Modo Rígido. |

## Instalação

Baixe o `Enclosed.apk` na página de [Releases](https://github.com/pernambucopirate/Enclosed/releases) e abra-o, ou
instale pelo computador:

```bash
adb install -r Enclosed.apk
```

> Algumas versões do Android mostram **"Configuração restrita"** ao ativar a Acessibilidade de apps instalados fora da
> loja: abra *Info do app → ⋮ → Permitir configurações restritas* e tente de novo. Instalar pelo `adb` costuma evitar isso.

## Primeira configuração

Abra o Enclosed: o cartão **Configure em 1 minuto** leva direto a cada tela.

1. **Acesso ao uso** — mede o tempo de tela.
2. **Acessibilidade** → *Enclosed · Proteção* — detecta e bloqueia o app aberto.
3. **Anti-desinstalação** (administrador do dispositivo) — recomendado.
4. **Bateria sem restrição** — o sistema não pausa o Enclosed.
5. **Acesso às notificações** — opcional, para esconder notificações de apps bloqueados.

**Acessibilidade sempre ligada (recomendado).** O Android às vezes desliga a Acessibilidade de apps instalados fora da
loja. Rode uma vez com o celular no USB e o Enclosed passa a religá-la sozinho (isso também libera a economia de bateria
do *Fique Fora do Celular*):

```bash
adb shell pm grant io.github.pernambucopirate.enclosed android.permission.WRITE_SECURE_SETTINGS
```

**Device Owner (opcional, blindagem máxima).** Remova temporariamente todas as contas em *Configurações → Senhas e
contas* e rode:

```bash
adb shell dpm set-device-owner io.github.pernambucopirate.enclosed/.service.AdminReceiver
```

Depois adicione as contas de volta. Para desfazer: *aba Proteção → Remover Device Owner* (fora do Modo Rígido).

> ⚠️ O Modo Rígido não tem botão de desligar antes do prazo. A única saída real é esperar ou um reset de fábrica.
> Escolha os prazos com cuidado.

## Versões antigas do Android

Tudo funciona a partir do Android 7.0, com algumas diferenças impostas pelo sistema:

| Android | Diferença |
|---|---|
| 7.x | Notificações de apps bloqueados são dispensadas em vez de adiadas; a janela flutuante não é cronometrada. |
| 7.x – 8.x | O tempo de tela conta o app em primeiro plano mesmo com a tela bloqueada (nas versões novas só conta tela de verdade). |
| 7.x – 12 | O idioma é escolhido dentro do app (no Android 13+ também aparece em *Configurações → Idiomas do app*). O bloco das Configurações rápidas precisa ser adicionado à mão. |

## Compilar a partir do código

Requisitos: JDK 17 e Android SDK (o Android Studio instala os dois).

```bash
git clone https://github.com/pernambucopirate/Enclosed.git
cd Enclosed
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Sem chave de assinatura, o release é assinado com a chave de debug. Para usar a sua, crie
`app/keystore.properties` (ignorado pelo Git):

```properties
storeFile=release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

O workflow do GitHub Actions compila o APK a cada push e publica uma Release quando você envia uma tag `v*`.
Para assinar lá, cadastre os secrets `ENCLOSED_KEYSTORE_BASE64`, `ENCLOSED_KEYSTORE_PASSWORD`,
`ENCLOSED_KEY_ALIAS` e `ENCLOSED_KEY_PASSWORD`.

## Limitações conhecidas

- Navegadores fora da lista acima não têm os sites bloqueados (bloqueie o navegador inteiro numa regra, se precisar).
- Se um navegador mudar a barra de endereço numa atualização, o bloqueio de sites nele pode parar até o Enclosed ser atualizado.
- Durante o Modo Rígido, o Enclosed só pode ser atualizado com `adb install -r` (o instalador fica bloqueado).
- Não ative a "Proteção avançada" do Android: ela desliga a Acessibilidade de apps que não são ferramentas de acessibilidade.

## Apoie o projeto

Eu criei esse projeto para mim e, após usá-lo, decidi compartilhar com os outros. Obrigado por usá-lo.

- ☕ [Ko-fi](https://ko-fi.com/pernambucopirate)
- 🇧🇷 Pix: `7794a7c2-b1c8-4f7a-af95-3ae05116a46c`

## Licença

O Enclosed é software livre: você pode redistribuí-lo e/ou modificá-lo sob os termos da
[GNU General Public License v3.0](LICENSE) ou (a seu critério) qualquer versão posterior.
