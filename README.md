# ApexSpeed — Velocímetro Automotivo GPS Profissional

Aplicativo Android nativo desenvolvido em **Kotlin + Jetpack Compose + Canvas 2D**, com estética escura OLED estilo *Need for Speed* / Automotive HMI, **100% offline** (fontes e gráficos embutidos em `res/`).

## 📲 Download do APK
**[Clique aqui para baixar o ApexSpeed-v1.3.0.apk](https://github.com/habner0420-spec/ApexSpeedometer/raw/apk-download/ApexSpeed-v1.3.0.apk)**

Ou acesse a página de Releases: [Releases no GitHub](https://github.com/habner0420-spec/ApexSpeedometer/releases/latest) / [ApexSpeed-v1.3.0.apk (branch `apk-download`)](https://github.com/habner0420-spec/ApexSpeedometer/blob/apk-download/ApexSpeed-v1.3.0.apk) — compatível com Android 8.0+ (API 26+).

## Recursos Principais
- **Mapa GPS Real + Mapas Offline por Região (OSMdroid)** — 3 modos (`Sem Mapa`, `Tela Dividida` e `Mapa Tela Cheia + HUD Compacto`), estilo escuro *CartoDB Dark Matter* (com troca para *OSM Ruas* e *Esri Satélite*), seta vetorial seguindo o `bearing` do GPS, trajeto ciano, download offline por área visível ou raios (`10`, `20`, `35 km`) e chave **Forçar Modo Offline**.
- **Locais Principais (POIs) & Busca Rápida 100% Offline (Overpass API)** — coleta automática por região de Postos, Oficinas/Borracharias, Hospitais/UPAs, Mercados/Farmácias e Polícia/PRF salvos em JSON local, chips de filtro no mapa, busca offline ordenada por distância do GPS e card de detalhe com linha tracejada de referência.
- **Player de Música Automotivo + AURA** — controles grandes (**Anterior**, **Play/Pause 56dp**, **Próxima**), detecção em tempo real de áudio tocando e botão 1-toque para abrir o **AURA** (ou outro player configurado).
- **10 Velocímetros Exclusivos** (deslize para os lados para trocar):
  1. **Onix GM Digital** — 32 LEDs em arco superior + alternância *Azul Ice* / *Âmbar Clássico*
  2. **Audi RS Virtual Cockpit** — visual S-Line preto/vermelho + pressão *Turbo Boost (+0.0 a +1.8 BAR)*
  3. **Porsche 911 GT3 Classic** — mostrador circular dourado/âmbar com anel progressivo de RPM
  4. **Supercar F1 Racing** — dígitos itálicos, marcha gigante, radar de *Força G* e *Shift-Light* de 15 LEDs
  5. **Tesla HUD Minimal OLED** — minimalismo puro, barra *Regen/Power* e placa de limite interativa
  6. **JDM Supra / Skyline 90s** — gráfico de RPM fluorescente ascendente retrô anos 90
  7. **NFS Underground Neon** — arco neon ciano/verde com rastro luminoso (*glow*) e leitura digital
  8. **Copa Turbo** — visual de competição vermelho/laranja com *redline*, pressão e marcha
  9. **Cyberpunk Quadra** — moldura octogonal angular em amarelo elétrico, ciano e vermelho (260 km/h)
  10. **Muscle V8 Cromado** — aro metálico escovado com rebites, iluminação quente e ponteiro vermelho
- **Dashcam em Segundo Plano (CameraX + `LifecycleService`)** — continua gravando mesmo saindo do app ou desligando a tela, salvando em `Movies/VelocimetroDashcam` (`REC_AAAA-MM-DD_HH-mm-ss.mp4`), com notificação persistente e botão *"Parar Gravação"*.
- **4 Modos de Layout + Troca Rápida (`⇅`)**: *Só Velocímetro*, *Velocímetro + Mini Câmera (PiP)*, *Tela Dividida 50/50* (lado a lado em paisagem, cima/baixo em retrato) e *Câmera Cheia + Mini Velocímetro* (vidro escuro translúcido).
- **Janela Flutuante Arrastável + 3 Tamanhos (`P`, `M`, `G`)** — arraste com o dedo (`detectDragGestures`), limitada à tela com `coerceIn`, mais escala do velocímetro principal (`100%`, `85%`, `70%`).
- **Configurações da Dashcam** — resolução `720p` / `1080p`, microfone `Ligado / Desligado` e divisão automática `Contínuo` / `A cada 5 min`.
- **GPS Real + Simulador Integrado** — `FusedLocationProviderClient` com filtro anti-ruído (< 2 km/h) e modo simulador com 6 marchas (*Segure para Acelerar* e *Auto Demo*).
- **Computador de Bordo** — `TRIP` (com reset), `ODO` (salvo em DataStore) e `VEL. MÁX`.
- **Cronômetro 0–100 km/h** — início automático com recorde pessoal salvo.
- **Modo HUD (Espelho)** — espelha a tela horizontalmente (`scaleX = -1f`) para reflexo no para-brisa à noite.
- **Alerta de Limite de Velocidade** — `OFF`, `60`, `80`, `100`, `120 km/h` com borda pulsante vermelha e alerta sonoro opcional.
- **Sintetizador de Motor (`AudioTrack`)** — desligado por padrão, com perfis **4cc Turbo** (com espirro na troca), **V8 Muscle** e **F1 V10**.
- **Modo Painel Real** — tela sempre acesa (`FLAG_KEEP_SCREEN_ON`), tela cheia imersiva e controles com auto-hide (5s).

## Como Compilar
```bash
./gradlew assembleDebug
```
O APK será gerado em `app/build/outputs/apk/debug/app-debug.apk`.
