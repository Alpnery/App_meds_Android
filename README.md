# Medicação

App para gerir a medicação: lembretes de tomas, confirmação do que já foi tomado,
aumento gradual de dose, controlo de stock, avisos para renovar receitas e
verificação básica de interações. Os dados ficam só no telemóvel, sem conta nem internet.

Feita em Kotlin com Compose Multiplatform: por agora só Android, preparada para iPhone e Mac.

## Funcionalidades (v0.1)

- **Hoje**: tomas do dia com os botões *Tomei* e *Saltar*, avisos e medicamentos "se necessário".
- **Aviso de toma duplicada**: se a toma já foi registada, a app avisa antes de registar outra.
  Para "se necessário" respeita o intervalo mínimo e o máximo por dia.
- **Horários**: todos os dias, dias da semana, de N em N dias, ou se necessário; data de fim opcional.
- **Aumento gradual de dose**: etapas (ex.: 7 dias com 1, 7 dias com 2, depois sempre 3).
- **Lembretes**: notificação à hora certa com *Tomei*, *Adiar 10 min* e *Saltar*.
- **Stock**: desconta a cada toma, prevê o dia em que acaba e avisa com antecedência.
- **Receitas**: validade e embalagens por levantar; avisa para pedir nova receita.
- **Interações**: substância repetida em dois medicamentos e uma lista de interações
  conhecidas entre grupos comuns. É uma ajuda: não substitui o médico ou o farmacêutico.
- **Catálogo**: sugestões de medicamentos comuns em Portugal ao escrever o nome.
  Qualquer medicamento pode ser escrito à mão.
- **Histórico**: tomas registadas e adesão nos últimos 7 e 30 dias.

## Estrutura

- `shared/` – código comum (dados, regras e ecrãs). Testes em `shared/src/commonTest` e `jvmTest`.
- `androidApp/` – app Android: alarmes, notificações e permissões.

## Compilar

Requer JDK 17+ e o Android SDK (API 37).

```
./gradlew :shared:jvmTest            # testes
./gradlew :androidApp:assembleDebug  # APK em androidApp/build/outputs/apk/debug/
```

A cada push para `main`, o GitHub Actions corre os testes e gera o APK (separador *Actions*).
