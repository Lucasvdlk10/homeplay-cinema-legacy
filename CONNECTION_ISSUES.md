# HomePlay Cinema 1.2 | Diagnóstico de conexão / Connection report

## Português — por que aparece “Notebook indisponível”?

**Em aberto.** A TV às vezes deixava de encontrar o notebook após reiniciar. O relato associava a falha a uma possível mudança de IP ou MAC. Não houve captura antes/depois que comprovasse a troca. Houve, sim, uma observação direta: o servidor estava parado quando o diagnóstico começou. Mesmo uma reserva DHCP perfeita não faria a porta responder nesse estado.

Base: relato e `ESTADO.md` de 20/12/2026, registros de instalação 1.0–1.3, cópia pré-DLNA e leitura do cliente 1.2 e servidor 1.5.0. A investigação começou antes da atualização visual 1.2. O relato não prova que essa atualização introduziu a falha. Este é um resumo público, não uma exportação de logs. Os dois IPv4 privados abaixo foram anonimizados para exemplos genéricos, não valores a copiar para outra rede.

### Evidências e tentativas — 20/12/2026

| Camada | Observado ou alterado | Limite da evidência |
|---|---|---|
| Rede | Windows 11 via Ethernet, notebook `192.168.1.55` por DHCP e TV `192.168.1.50`. Pares IP/MAC observados correspondiam às reservas informadas. Wi-Fi do notebook desconectado, MAC aleatório indicado como desligado. | Sem acesso à tabela do roteador: escopo DHCP, reservas efetivas, conflitos e isolamento de clientes/AP não confirmados. Não se alterou o roteador. MACs e nome da rede omitidos. |
| Processo | `HomePlay-Media.cmd` existia em Inicializar, mas `StartupApproved` indicava desativado (primeiro byte `03`). Servidor inicialmente ausente. Execução manual do script: acompanhamento excedeu o prazo, mas `pythonw.exe` ficou ativo. Confirmados TCP 8097 e UDP 8098 em `0.0.0.0` e `GET /api/health` local HTTP 200, HomePlay 1.5.0. | Um retorno local não testa a rota TV → notebook. O script evita duplicação ao detectar TCP 8097 em escuta, sem comprovar a identidade ou a saúde do processo. |
| TV | O usuário confirmou conexão e exibição da biblioteca antes da mudança de firewall. O ping da TV para o notebook não respondeu. | ICMP sem resposta não prova bloqueio de TCP ou isolamento. A conexão já funcionava antes da troca de perfil. |
| Windows | Após ponto de restauração e confirmação de rede confiável, Ethernet Pública → Privada. Regras de entrada passaram de qualquer perfil para Privado, mantendo restrição ao executável, IP da TV e TCP 8097/UDP 8098. | Não foi uma abertura geral. Se a TV mudar de IP, a regra limitada ao endereço antigo pode deixar de corresponder. Não houve alteração de drivers. |
| Inicialização | Tarefa `HomePlay Cinema - Inicializacao`, logon interativo, privilégios limitados, atraso de 15 s, mesmo script. Teste manual: `LastTaskResult = 0`, servidor continuou ativo sem processo duplicado. | Não é um serviço no boot. Antes de entrar no Windows, durante o atraso ou com o notebook suspenso, a TV pode não encontrar o serviço. O teste com processo já ativo não demonstrou partida a frio. |
| Player | Registros da 1.0: 23/23 respostas parciais HTTP 206, inclusão/remoção de um item temporário, pausa, busca e legenda. Depois, biblioteca abriu na 1.2 sem aviso de indisponibilidade. | A abertura posterior é evidência pontual, não um ciclo completo de reinicialização nem teste prolongado. Suspensão por tempo estava desativada em bateria e tomada; ação da tampa não verificada. |

### De onde vem a mensagem na 1.2

1. `MainActivity.refresh()` chama `discover()`: envia `HOMEPLAY_DISCOVER_V1` com nonce para `255.255.255.255:8098`, espera um único datagrama por até 1.200 ms e confere a assinatura HMAC da resposta usando o IP de origem e a porta 8097. O servidor responde pela interface da rota até o cliente. Isso está no código; não havia captura na TV provando qual caminho foi usado no incidente.
2. Em exceção, usa o host salvo ou, se não houver, o endereço compilado (original: `http://192.168.1.55:8097`). O valor padrão não substitui uma preferência antiga quando o broadcast falha. Não há campo de hostname nessa tela. A cópia pública usa `server_ip` no build.
3. `POST /api/session` → `GET /api/library`. Sessão associada ao IP de origem por 120 s. Limites HTTP: conexão 2,2 s; leitura 15 s; limite de resposta no cliente próximo de 8 MB. A listagem pode criar miniaturas de forma síncrona. O host é salvo após sucesso. A reprodução usa `/media/` e requisições Range; as legendas pedem nova sessão.
4. Erros de descoberta seguidos de falha do endereço alternativo, sessão recusada, timeout, catálogo inválido ou outro erro na atualização convergem para “Notebook indisponível • OK para tentar novamente”. OK ou retorno ao app pode repetir a consulta. Não há repetição temporizada como na 1.3. A mensagem não identifica a camada que falhou.

### Como ajudar a reproduzir

Em rede privada isolada, use só conteúdo sintético e a mesma configuração local para servidor e build. Não teste duas instâncias na mesma porta. Em cada etapa, anote horário relativo ao boot e ao logon, se o app já estava aberto, etapa da falha, status HTTP e tempo até listar e reproduzir. Não publique IPs adicionais, MACs, cabeçalhos de autorização, assinaturas, nomes de arquivos ou logs brutos.

- Reiniciar notebook: observar antes do logon, imediatamente depois e após os 15 s. Comparar processo dono das portas, saúde local e consulta feita pela TV. Repetir com OK e ao retomar o app sem reconfigurar.
- Reiniciar de fato a TV, não só sair do standby; depois, se possível, reiniciar o roteador separadamente. Conferir reservas, faixa dinâmica, interface ativa, perfil do firewall, escopo remoto e isolamento de clientes. Testar tampa, suspensão/retomada e reprodução longa.
- Em uma instalação de teste, comparar cache vazio e host salvo obsoleto, broadcast recebido e ausente, e miniaturas frias e quentes. Medir UDP, sessão, catálogo e primeiro bloco de mídia separadamente. Hipóteses a testar: corrida na inicialização, cache obsoleto e demora na listagem. Nenhuma é causa única comprovada.

### Por que migrar para DLNA — 21/12/2026

O objetivo era recuperar a biblioteca sem intervenção quando o notebook voltasse. A 1.3 substituiu o servidor Python dependente de logon, a descoberta proprietária e a sessão por Windows Media Player (`WMPNetworkSvc` automático), SSDP, ContentDirectory e HTTP. Descarta a localização inválida e repete a busca em primeiro plano com espera crescente até 30 s. Ainda restringe a origem ao IPv4 configurado; DLNA não conserta DHCP nem muda regras de firewall automaticamente.

No teste isolado foram conferidos 28/28 itens, reprodução e busca, além de reconexão após reiniciar serviço e aplicativo. Depois de um boot real do notebook, o catálogo voltou sozinho após indisponibilidade inicial; TCP 10243 estabelecida com a TV e áudio/vídeo ativos. A TV voltou do standby, sem boot completo comprovado. Não houve validação de reinício do roteador. O servidor antigo foi preservado para reversão, não usado pelo cliente 1.3. Esses resultados não encerram a investigação da 1.2.

---

## English — why does the TV say “Notebook indisponível” (laptop unavailable)?

**Open issue.** The TV intermittently lost the laptop after restarts. The report associated this with possible IP or MAC changes. No before/after capture demonstrated such a change. One condition was observed directly: the server was not running at the start of diagnosis. Even a correct DHCP reservation cannot make a stopped server respond.

Sources: December 20, 2026 incident report and `ESTADO.md`, installation notes for 1.0–1.3, pre-DLNA snapshot, client 1.2 and server 1.5.0 source. Investigation began before the 1.2 visual update. There is no evidence that update introduced the problem. This is a public summary, not a log dump. The two private IPv4 addresses describe the original setup; do not copy them into another network.

### Evidence and interventions — December 20, 2026

| Layer | Observation or change | What it does not establish |
|---|---|---|
| Network | Windows 11 over Ethernet, laptop `192.168.1.55` (anonymized example) via DHCP, TV `192.168.1.50`. Observed IP/MAC pairs matched reported reservations. Laptop Wi-Fi disconnected; randomized Wi-Fi MAC reported off. | Router configuration was not inspected or changed. Reservation enforcement, DHCP scope, conflicts and client/AP isolation remain unverified. Actual MACs and network name omitted. |
| Process | `HomePlay-Media.cmd` existed in Startup, but `StartupApproved` marked it disabled (first byte `03`). Server initially absent. Monitoring timed out during manual launch, yet `pythonw.exe` stayed up. TCP 8097 and UDP 8098 bound to `0.0.0.0`; local `GET /api/health` returned HTTP 200, HomePlay 1.5.0. | Local health does not test the TV path. The launcher checks for a listener on 8097 to prevent duplicates, not its identity or health. |
| TV | The user confirmed the TV connected and displayed the library before the firewall change. A ping from TV to laptop went unanswered. | No ICMP reply does not establish blocked TCP or client isolation. A connection worked before the profile change. |
| Windows | After a restore point and trust confirmation, Ethernet changed from Public to Private. Inbound rules moved from any profile to Private, still scoped to the executable, TV address and TCP 8097/UDP 8098. | Not a blanket allow rule. A changed TV address could fall outside the rule. No drivers were changed. |
| Startup | `HomePlay Cinema - Inicializacao` scheduled at interactive logon with limited privileges, a 15 s delay and the same launcher. Manual run: `LastTaskResult = 0`, existing process remained active, no duplicate. | Not a boot service. Before logon, during the delay or in sleep the server may be unavailable. A manual run with a live server does not establish cold startup. |
| Playback | 1.0 records show 23/23 HTTP 206 partial responses, adding/removing a temporary item, pause, seek and subtitles. Later the 1.2 library opened without the error. | A later successful launch is not sustained playback or a controlled restart cycle. Timed sleep was disabled on AC and battery; lid-close action was not verified. |

### Client 1.2 failure path

1. `MainActivity.refresh()` calls `discover()`. It broadcasts `HOMEPLAY_DISCOVER_V1` plus a nonce to `255.255.255.255:8098`, waits up to 1,200 ms for one datagram and checks its HMAC using the sender IP and port 8097. The server selects the address routed to the client. This is source evidence, not a packet capture proving discovery succeeded during the incident.
2. On exception, the client uses a saved host, otherwise the compiled default (originally `http://192.168.1.55:8097`). A stale saved host takes precedence if broadcast fails. There is no hostname field on that screen. The public build uses `server_ip`.
3. `POST /api/session` → `GET /api/library`. Sessions are tied to the source IP for 120 s. HTTP connect/read timeouts are 2.2 s/15 s; the client limits responses to approximately 8 MB. Listing can generate thumbnails synchronously. Success stores the host. Playback uses `/media/` with Range requests; subtitles request a new session.
4. Failed discovery followed by an unreachable fallback, refused sessions, timeouts, invalid catalog data and other refresh errors all lead to “Notebook indisponível • OK para tentar novamente”. OK or returning to the app can retry. Unlike 1.3 there is no timed retry. The message does not identify the failed layer.

### Reproduction checklist

Use an isolated trusted network, synthetic content and matching local settings for host and build. Do not run two servers on the same port. Record elapsed time since boot and logon, whether the app was already open, failing stage, HTTP status, time to list and time to playback. Do not post additional IPs, MACs, authorization headers, signatures, filenames or raw logs.

- Restart the laptop. Observe before logon, just after logon and after the 15 s delay. Compare port ownership, local health and TV requests. Retry with OK and app resume without reconfiguring.
- Cold boot the TV instead of waking it. If possible, restart the router separately. Check reservations, pool, active interface, firewall profile and remote scope, client isolation, lid closure, sleep/resume and sustained playback.
- On a test installation, compare empty vs stale host cache, broadcast received vs missing, and cold vs warm thumbnails. Time UDP, session, library and first video block separately. Startup race, stale cache and slow listing are hypotheses, not established root causes.

### Why DLNA — December 21, 2026

The goal was automatic recovery when the laptop returned. Version 1.3 replaced the logon-dependent Python server, custom discovery and session with Windows Media Player (`WMPNetworkSvc` on automatic startup), SSDP, ContentDirectory and HTTP. It drops invalid cached locations and retries in the foreground with increasing delays up to 30 s. It still restricts sources to a configured IPv4 address; DLNA does not repair DHCP or update firewall scopes.

Isolated tests verified 28/28 items, playback, seeking and recovery after service and app restarts. Following an actual laptop boot, the library recovered automatically after initial unavailability, with TCP 10243 established to the TV and active video/audio. The TV resumed from standby; a full TV reboot was not established. No router reboot was validated. The old server was retained for rollback but not used by the 1.3 client. These results do not resolve the legacy issue.
