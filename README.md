# AgroData

Aplicativo Android nativo (Kotlin + Jetpack Compose) para coletar dados de experimentos agronômicos no campo, **100% offline**, e exportar CSV pronto para o R.

## O que ele faz

- **Montar:** nome, local, data; fatores e níveis (fatorial automático); delineamento DIC, DBC ou parcelas subdivididas em blocos; nº de repetições/blocos; variáveis-resposta com unidade.
- **Croqui:** sorteio com semente (reprodutível; a mesma semente dá o mesmo croqui do protótipo web), parcelas numeradas 101, 102… por bloco. **Ou croqui próprio:** importe um CSV ou cole da planilha (colunas `parcela`, `bloco` e uma por fator; a ordem das linhas vira a ordem de coleta), exporte o croqui para editar no Excel e ajuste/adicione/exclua parcelas tocando nelas.
- **Coletar:** uma parcela por vez, campos grandes com teclado numérico, vírgula ou ponto decimal, Enter avança, mapa de parcelas coletadas, tela não apaga durante a coleta.
- **Exportar:** CSV (vírgula/ponto para `read.csv` ou ponto e vírgula/vírgula para `read.csv2`) e script R com ANOVA (`aov` e ExpDes.pt). Envia por WhatsApp, e-mail, Drive, ou salva no celular.
- **Backup:** salva/importa JSON. Lê backups do protótipo web "Caderno de campo".

Os dados ficam num arquivo dentro do app e são gravados automaticamente a cada digitação.

## Caminho 1 — gerar o APK pelo GitHub (sem instalar nada no computador)

1. Crie uma conta em github.com (grátis) e um repositório novo chamado `AgroData` (pode ser privado).
2. Na página do repositório, clique em **Add file → Upload files** e arraste **todo o conteúdo** desta pasta (incluindo a pasta `.github`). Clique em **Commit changes**.
   - Se o navegador esconder a pasta `.github`, crie o arquivo manualmente: **Add file → Create new file**, nome `.github/workflows/build.yml`, e cole o conteúdo do arquivo.
3. Abra a aba **Actions**. A compilação começa sozinha (leva ~5 minutos).
4. Quando ficar verde, clique na execução e baixe **AgroData-apk** no fim da página. Descompacte: dentro está `AgroData.apk`.
5. Passe o APK para o celular e toque nele. O Android vai pedir para permitir "instalar apps desconhecidos" — permita para o app que você usou para abrir o arquivo.

Se a compilação ficar vermelha, abra o passo "Compilar", copie as últimas linhas do erro e mande para o Claude corrigir.

## Caminho 2 — Android Studio

1. Instale o Android Studio (developer.android.com/studio).
2. **File → Open** e escolha esta pasta. Espere o Gradle sincronizar.
3. Conecte o celular com a depuração USB ativada e clique em ▶ Run.

## Estrutura

```
app/src/main/java/com/agrodata/app/
  Modelo.kt          dados (mesmo formato JSON do protótipo web)
  Logica.kt          fatorial, sorteio do croqui, validação, progresso
  Exportacao.kt      CSV, script R, compartilhar/salvar
  Repositorio.kt     gravação local em JSON
  AppViewModel.kt    estado do app
  MainActivity.kt    navegação (Experimentos, Montar, Coletar, Exportar)
  ui/                telas em Jetpack Compose
```

Requisitos: Android 8.0 ou mais novo.
