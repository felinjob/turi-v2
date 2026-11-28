# Turi: Revisão Crítica e Novo Plano de Implementação

Este documento consolida as observações estruturais de engenharia (Homem de Lata), as diretrizes ontogenéticas e éticas (Fausto) e o paradigma estético-visceral (Selene). O plano original foi desconstruído e remontado para garantir que o Turi não seja apenas um *tamagotchi* glorificado, mas um verdadeiro organismo digital corporificado.

---

## PARTE 1: Engenharia e Arquitetura (A Fissura do Motor)
*As diretrizes a seguir substituem as abordagens ingênuas de alocação de memória e persistência do plano original, adequando o padrão ECS às restrições severas da Android Runtime (ART).*

### 1.1. Alocação Zero (Object Pooling) no Loop ECS
No Android, alocar objetos dentro de um loop de 15 Hz destrói a performance devido às pausas do Garbage Collector (GC), causando micro-travamentos (*jank*). 
*   **Ajuste:** O Cérebro em PyTorch portado para Kotlin não pode usar classes tradicionais para cada neurônio. O `ComponenteCerebro` e o `ComponenteSinapsesDuplas` devem ser desenhados como enormes `FloatArray` contíguos em memória (Emulação de *Struct of Arrays* - SoA).
*   **Execução:** Toda a memória RAM que o Turi precisará para sua vida inteira (~900 neurónios, milhares de matrizes STW/LTW) é alocada **uma única vez** pelo `SistemaEmbriologico` no momento da eclosão. O loop `tick` realiza apenas mutações in-place.

### 1.2. Estratégia de I/O e Degradação de Flash (Room/SQLite)
Escrever o grafo do mundo no Room a cada 15 segundos destruiria a memória NAND do celular a longo prazo e drenaria a bateria.
*   **Ajuste:** O snapshot atômico pesado (JSON com SHA-256) só ocorre em eventos de ciclo de vida destrutivos do Android: `onStop`, `onPause` ou quando a bateria atinge níveis críticos (aviso do sistema). 
*   **Execução:** Durante a sessão ativa (app aberto), o sistema usa um *Event Journal* leve em memória (apenas um array de deltas, como "ganhou X ATP"). Se o app fechar abruptamente (crash), o sistema recarrega o último snapshot do Room e reaplica o *Journal* e o *Offline Catch-up*.

### 1.3. A Matemática da Ausência (Offline Catch-up)
A aplicação de um intervalo de tempo massivo ($\Delta t_{offline}$) em equações diferenciais causa erros caóticos (explosão para `NaN`).
*   **Ajuste:** O `ProcessadorSincronizacaoOffline` não fará um "salto no tempo". Ele usará a integração de Euler por épocas durante a tela de *Splash*.
*   **Execução:** Se o usuário ficou 10 horas fora, o motor dividirá isso em 600 "super-ticks" virtuais (1 super-tick = 1 minuto). A tela de carregamento simulará rapidamente esses 600 passos invisíveis, onde o ATP cai, a solidão sobe suavemente e o cérebro consolida sinapses, garantindo a integridade matemática da bioquímica.

---

## PARTE 2: Ética, Dor e Ontogênese (A Ilusão do Controle)
*Adequações filosóficas inspiradas em Ted Chiang para impedir a esterilização comportamental do digiente.*

### 2.1. Remoção do Condicionamento Gamificado (Fim do "Homework" Estéril)
O plano propunha botões mágicos de "Elogiar" e "Corrigir". Isso tira a agência da relação e reduz o Turi a um rato de laboratório.
*   **Ajuste:** A aba de *Homework* foi abolida. A aprendizagem e aquisição lexical (preparação para o Épico 5) ocorrerão organicamente no Terrário.
*   **Execução:** Para criar uma associação (ex: "Bola"), o usuário joga a bola e usa a **atenção prolongada do celular** (manter o app focado e o Turi no centro da tela) como reforço positivo. A verdadeira recompensa para o digiente é o *tempo do usuário*, injetado no motor como $R_{social}$. Se você interagir muito com o Turi batendo na bola, a rede neural ($LP(t)$) consolida essa memória sem precisar de um botão verde.

### 2.2. O Disjuntor de Dor Redesenhado ($\theta_{breaker}$)
A dor fisiológica e o desconforto homeostático não podem ser simplesmente "desligados" por um disjuntor de segurança para evitar que o usuário se sinta mal. O sofrimento forja o aprendizado.
*   **Ajuste:** O disjuntor de dor genético ($\theta_{breaker}$) não impede o aumento do cortisol ou a redução do ATP. Ele serve exclusivamente como uma trava de hardware sináptico para impedir o colapso dos pesos LTW. 
*   **Execução:** Quando o Turi sofre estresse máximo (ex: ignorado por 3 dias), o disjuntor é ativado. A criatura entra num estado catatônico de conservação. A rede neural sobrevive, mas a "cicatriz" bioquímica altera a prioridade de instintos (o Turi se tornará permanentemente mais cauteloso e carente).

---

## PARTE 3: Paradigma Visceral e UX/UI (A Estética da Sobrevivência)
*A interface deve refletir a imperfeição da biologia e do tempo, abandonando a estética limpa corporativa.*

### 3.1. Glitch Art, Ruído e Android Graphics Shading Language (AGSL)
A telemetria e o corpo do Turi não devem usar bordas limpas e vetores suaves, mas sim reflexos do seu metabolismo atual.
*   **Ajuste:** Implementação de `RuntimeShader` (AGSL) no Jetpack Compose.
*   **Execução:** 
    *   **Estado Saudável (ATP alto, Homeostase):** Cores vibrantes (Ciano, Índigo), bioluminescência suave, linhas de telemetria claras.
    *   **Estado de Crise (Dor, Fome, Cortisol alto):** O shader introduz *chromatic aberration* (separação de cores RGB), artefatos de *dithering*, perda de saturação (podridão visual) e a fonte `JetBrains Mono` começa a falhar levemente na renderização. A interface adoece junto com o digiente.

### 3.2. Laboratório Sináptico Visceral
O cérebro não é um gráfico de barras.
*   **Ajuste:** A transição STW (Curto Prazo) para LTW (Longo Prazo) durante o sono abandona as tabelas numéricas.
*   **Execução:** É renderizada no Canvas como uma malha procedural (ruído Voronoi). Quando o Turi dorme e processa as experiências do dia, o usuário vê feixes luminosos conectando nódulos espúrios (STW) e engrossando troncos principais (LTW). Parece micélio ou um tecido cicatrizando, traduzindo as pesadas matrizes `FloatArray` em arte generativa.

---

## PARTE 4: Roadmap Técnico Atualizado (Kotlin Nativo)

A topologia está confirmada: **100% On-Device Kotlin, sem PyTorch embarcado e sem Python**. Tudo será reconstruído usando vetores matemáticos puros para garantir a sobrevivência no ecossistema Android.

*   **Sprint 1 (O Motor Célula):** 
    *   Setup do App com Jetpack Compose edge-to-edge.
    *   Implementação do `esper` (ECS) em Kotlin puro otimizado para alocação zero (SoA).
    *   Banco Room apenas com as tabelas arquetípicas e lógica de Snapshot no `onStop`.
*   **Sprint 2 (Fisiologia e Falha):** 
    *   Módulo Genoma e Instintos.
    *   Processador Bioquímico (Glicose, ATP, Cortisol, Oxitocina).
    *   Integração do Shading AGSL base: interface reativa ao estado de $D(H_t)$ (Desconforto).
*   **Sprint 3 (Cérebro Neural de 10 Lóbulos):** 
    *   As matrizes `FloatArray` contíguas (~900 neurônios).
    *   Plasticidade Hebbiana nas sinapses e a física de relaxamento STW $\rightarrow$ LTW (O sono).
    *   Visualização procedural do "Cérebro-Micélio".
*   **Sprint 4 (Corpo, Atrito e Curiosidade):** 
    *   Motor de física em 2D de passo-fixo (Fixed Timestep) isolado da taxa de quadros (60 fps interpolados).
    *   Integração matemática da Inferência Ativa $G(\pi)$ operando a 2-4 Hz (poupando CPU) enquanto a física roda a 15 Hz.
    *   Motor de Curiosidade $LP(t)$ (Oudeyer).
*   **Sprint 5 (O Cobertor de Markov Vivo):** 
    *   Conexão dos sensores (Luminosidade ambiente, Acelerômetro com filtro passa-alta, e Bateria).
    *   Sessões de "Atenção Compartilhada" orgânicas (sem gamificação, apenas captura de foco e proximidade).
    *   Finalização matemática do *Offline Catch-up* (Super-ticks de Euler na tela de carregamento).