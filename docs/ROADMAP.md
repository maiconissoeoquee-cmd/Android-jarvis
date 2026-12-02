# JARVIS Android — evolução técnica

## Base implementada

- App nativo Kotlin, sem interface web embutida.
- Chat com histórico local.
- Entrada de voz sob demanda via serviço Android.
- Fala de resposta via TextToSpeech.
- Roteador de comandos locais.
- Configuração de endpoint, modelo e chave de API.
- Proteção da chave com Android Keystore e AES-GCM.
- Build automatizado e publicação de APK via GitHub Actions.

## Próximas integrações possíveis

1. Serviço de assistente padrão (VoiceInteractionService) e fluxo formal de solicitação do papel de assistente.
2. Ativação por palavra-chave usando implementação local dedicada e controles explícitos de bateria e privacidade.
3. Integrações adicionais por intents oficiais e APIs públicas do Android.
4. Testes instrumentados no dispositivo, cobertura do roteador e tratamento de erros por fabricante.
5. Histórico conversacional com contexto resumido configurável e opção de apagar dados.

## Critérios de segurança

- Não armazenar tokens de API em texto puro.
- Não automatizar toques nem usar AccessibilityService para contornar controles de outros apps.
- Não enviar mensagens ou realizar chamadas sem uma etapa clara de confirmação do usuário.
- Pedir permissões somente quando o recurso correspondente for utilizado.
- Não iniciar gravação contínua sem consentimento explícito e indicação visível.
