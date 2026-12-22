# HomePlay Cinema (Legacy — versão TCP)

🇧🇷 Português · 🇺🇸 [English](README.en.md)

Versão antiga do HomePlay Cinema, mantida pública **para documentar e investigar os problemas de conexão** que levaram à migração para DLNA. Se você entende de rede local/Windows e quer ajudar, comece pelo [CONNECTION_ISSUES.md](CONNECTION_ISSUES.md).

## O problema, em resumo

O app da TV conectava por TCP direto ao notebook num endereço fixo. Depois de reiniciar, o notebook às vezes aparecia indisponível — o relato associava a falha a uma possível mudança de IP/MAC, sem captura antes/depois que comprovasse a troca; numa observação direta, o servidor simplesmente estava parado quando o diagnóstico começou.

Tentado: reserva de IP/MAC no roteador, rede marcada como privada no Windows, regras de firewall restritas ao executável/IP da TV/portas (TCP 8097, UDP 8098) e inicialização automática do servidor no login. O que funcionou, o que não funcionou e o que ficou sem confirmação (tabela do roteador, escopo DHCP, isolamento de clientes/AP) está detalhado em [CONNECTION_ISSUES.md](CONNECTION_ISSUES.md), em português e inglês, com os IPs da rede original anonimizados para exemplos genéricos.

## Como era

- Última versão anterior ao DLNA: cliente **Android TV 1.2-visual-pipoca** e servidor Python **HomePlay 1.5.0**.
- O cliente transmite uma busca **UDP 8098** assinada na resposta, recorre ao host salvo ou configurado e abre uma sessão HTTP na **TCP 8097**.
- Esta cópia preserva a lógica de reconexão, não tenta corrigi-la.

> Segurança: o HTTP não usa TLS e as URLs de mídia/miniaturas não exigem sessão. Rode só em rede privada isolada, com arquivos de teste, firewall restrito ao executável/IP da TV/portas, e nunca redirecione as portas para a internet. O APK contém a chave de pareamento: nunca o publique.

## Como rodar

Requisitos: Windows 11, Python 3.10+ (biblioteca padrão), JDK 17, Android SDK Platform 35, Build-Tools 35.0.0, Platform-Tools (ADB) e Android TV API 26+ com depuração autorizada. Não requer Gradle.

O passo a passo completo (preparação, variáveis de ambiente, chave local, pareamento com `python settings.py --init`, configuração em `config.local.json`) está em [NOTES.md](NOTES.md#português). Resumo:

```powershell
python test_controls.py
python test_library.py
python build.py
python homeplay_server.py
```

Mantenha o servidor aberto e, em outro PowerShell na raiz (repetindo as variáveis de ambiente):

```powershell
Invoke-RestMethod http://127.0.0.1:8097/api/health
adb devices
adb install -r private/Cinema-legacy.apk
adb shell am start -n org.example.homeplay.cinema.legacy/.MainActivity
```

O padrão `bind` é `127.0.0.1` (só local). Para testar na TV, restrinja antes o firewall e só então configure `bind` como `0.0.0.0` em `config.local.json` e reinicie o servidor.

## Versão atual

A versão atual usa DLNA e está em [homeplay-cinema](https://github.com/Lucasvdlk10/homeplay-cinema).

## Licença

[MIT](LICENSE)
