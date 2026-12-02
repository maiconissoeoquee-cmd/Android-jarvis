# JARVIS Android

Assistente Android nativo em Kotlin, com interface de chat, entrada por voz, respostas faladas, comandos locais e conexão opcional com uma API compatível com OpenAI.

## Recursos locais

- Reconhecimento de fala do serviço instalado no Android (pt-BR), iniciado pelo usuário.
- Respostas faladas por TextToSpeech.
- Atalhos para Wi-Fi, Bluetooth, configurações, som, câmera, arquivos e galeria.
- Abertura de aplicativos conhecidos quando instalados.
- Pesquisa web, abertura de sites, alarmes e temporizadores.
- Discador com confirmação manual, consulta de hora, data e bateria.
- Histórico local do chat.

## Inteligência artificial

Para perguntas gerais, abra AJUSTES no app e informe a URL base do provedor (por exemplo, https://api.openai.com/v1), o identificador do modelo e sua própria chave de API. O endpoint deve oferecer a rota /chat/completions.

A chave é criptografada com AES-GCM usando uma chave mantida pelo Android Keystore. Quando você envia uma pergunta ao provedor, o texto é transmitido ao endpoint configurado. Não existe chave embutida no APK. Os comandos locais continuam disponíveis sem chave de IA.

## Voz e limites do Android

O microfone inicia somente quando a pessoa toca em FALAR. Dependendo do serviço do Android, o áudio pode ser processado remotamente. Esta versão não escuta uma palavra de ativação em segundo plano. Um assistente padrão com wake word exige integração específica com VoiceInteractionService, papel do sistema e permissões adequadas.

O app não pode silenciosamente ligar ou desligar Wi-Fi/Bluetooth, desbloquear o aparelho, enviar mensagens, realizar chamadas, nem controlar outros apps sem limites. Ações sensíveis abrem a tela oficial para confirmação.

## Compilar

Requisitos: JDK 17, Android SDK API 36 e Gradle 8.13.

Comando: gradle clean assembleDebug

APK gerado: app/build/outputs/apk/debug/app-debug.apk.

O GitHub Actions compila em cada push para main, publica o APK como artifact e cria um Release público.

## Compatibilidade

- minSdk 26 (Android 8.0)
- targetSdk 35
- Dispositivo principal de teste pretendido: Samsung Galaxy A51 com Android 13.
- Reconhecimento de voz depende de um serviço instalado e disponível.

## Estrutura

- app/src/main/java/com/maicon/jarvis/ — atividades, comandos, voz, rede e armazenamento seguro.
- app/src/main/res/ — layouts, temas, cores e ícone.
- .github/workflows/android-apk.yml — compilação e publicação automática.

## Segurança

Não há permissões de contatos, SMS, localização, câmera ou acessibilidade nesta versão. Câmera, discagem, alarmes e configurações são abertos por intents oficiais do Android.
