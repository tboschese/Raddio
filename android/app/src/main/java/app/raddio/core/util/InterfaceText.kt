package app.raddio.core.util

import app.raddio.core.model.CatalogOrigin
import app.raddio.core.model.CatalogPage
import app.raddio.core.model.MobileData
import app.raddio.core.model.Phase
import app.raddio.core.model.Sort
import app.raddio.core.model.UiLang

class InterfaceText(val lang: UiLang) {
    private fun t(pt: String, en: String) = if (lang == UiLang.EN) en else pt

    val discover = t("Descobrir", "Discover")
    val map = t("Mapa", "Map")
    val styles = t("Estilos", "Styles")
    val favorites = t("Favoritas", "Favorites")
    val back = t("Voltar", "Back")
    val searchStations = t("Buscar rádios", "Search stations")
    val aboutTitle = t("Sobre o Raddio", "About Raddio")
    val removeFavorite = t("Remover das favoritas", "Remove from favorites")
    val addFavorite = t("Adicionar às favoritas", "Add to favorites")
    val pause = t("Pausar", "Pause")
    val play = t("Ouvir", "Play")
    val exploreByStyle = t("Explore por estilo", "Explore by style")
    val seeAll = t("Ver todos", "See all")
    val clearFilter = t("Limpar filtro", "Clear filter")
    val updatingCatalog = t("Atualizando catálogo…", "Updating the catalog…")
    val commercialFree = t("Sem comerciais", "Commercial-free")
    val commercialFreeBody = t(
        "Só entra a emissora que declara isso na própria página. O estilo não basta.",
        "Only a station that says so on its own site. The style is not enough.",
    )
    val noStations = t("Nenhuma estação", "No stations")
    val filterEmptyBody = t(
        "Esse filtro não tem rádios no catálogo disponível.",
        "This filter has no stations in the available catalog.",
    )
    val worldOnMap = t("O MUNDO NO MAPA", "THE WORLD ON THE MAP")
    val chooseCountry = t("Escolher um país", "Choose a country")
    val mapHint = t(
        "Toque no mapa ou busque pelo nome. A rádio que está tocando continua.",
        "Tap the map or search by name. The station that's playing keeps going.",
    )
    val cancel = t("Cancelar", "Cancel")
    val tryAgain = t("Tentar de novo", "Try again")
    val playPick = t("Ouvir seleção", "Play the pick")
    val pickKicker = t("SELEÇÃO RADDIO", "RADDIO PICK")
    val heroLine1 = t("Sons sem", "Sound without")
    val heroLine2 = t("fronteiras.", "borders.")
    val heroBody = t(
        "Uma volta ao mundo pelas ondas do rádio.",
        "A trip around the world on the radio.",
    )
    val exploreMap = t("Explorar mapa-múndi", "Explore the world map")
    val selected = t("selecionado", "selected")
    val notSelected = t("não selecionado", "not selected")
    val country = t("País", "Country")
    val style = t("Estilo", "Style")
    val sort = t("Ordem", "Sort")
    val all = t("Todos", "All")
    val noBroadcasters = t("Nenhuma emissora", "No stations")
    val countryEmptyBody = t(
        "Esse país não tem rádios com o filtro atual.",
        "This country has no stations for the current filter.",
    )
    val clearStyle = t("Tirar estilo", "Clear style")
    val mapCredit = t(
        "Natural Earth · World Atlas. Fronteiras da fonte cartográfica, não uma posição política.",
        "Natural Earth · World Atlas. Borders follow the map source, not a political position.",
    )
    val allStyles = t("Todos os estilos", "All styles")
    val zoomOut = t("Reduzir mapa", "Zoom out")
    val zoomIn = t("Ampliar mapa", "Zoom in")
    val resetMap = t("Restaurar mapa", "Reset map")
    val any = t("Qualquer", "Any")
    val portuguese = t("Português", "Portuguese")
    val english = t("Inglês", "English")
    val spanish = t("Espanhol", "Spanish")
    val quality = t("Qualidade", "Quality")
    val language = t("Idioma", "Language")
    val clearFilters = t("Limpar filtros", "Clear filters")
    val noneFound = t("Nenhuma estação encontrada", "No stations found")
    val bitrateMissing = t(
        "Estações sem bitrate informado ficam de fora da qualidade mínima.",
        "Stations with no listed bitrate are left out of a minimum quality.",
    )
    val tryAnother = t("Tente outro estilo, país ou idioma.", "Try another style, country, or language.")
    val showMore = t("Mostrar mais rádios", "Show more stations")
    val orMore64 = t("64 kbps ou mais", "64 kbps or more")
    val orMore128 = t("128 kbps ou mais", "128 kbps or more")
    val orMore192 = t("192 kbps ou mais", "192 kbps or more")
    val allLanguages = t("Todos os idiomas", "All languages")
    val searchField = t("Buscar rádio, país ou estilo", "Search for a station, country, or style")
    val searchHint = t("Nome, país ou estilo", "Name, country, or style")
    val clearSearch = t("Limpar busca", "Clear search")
    val countries = t("Países", "Countries")
    val searching = t("Buscando…", "Searching…")
    val couldNotRefresh = t("Não foi possível atualizar", "Couldn't refresh")
    val tryName = t(
        "Tente o nome da emissora, um estilo ou um país.",
        "Try a station name, a style, or a country.",
    )
    val clear = t("Limpar", "Clear")
    val saved = t("Salvas", "Saved")
    val recent = t("Recentes", "Recent")
    val noSaved = t("Nenhuma rádio salva", "No saved stations")
    val nothingYet = t("Nada por aqui ainda", "Nothing here yet")
    val savedBody = t(
        "Toque no coração de uma estação. Ela fica neste aparelho.",
        "Tap a station's heart. It stays on this device.",
    )
    val recentBody = t(
        "Uma rádio entra aqui quando começa a tocar.",
        "A station shows up here once it starts playing.",
    )
    val export = t("Exportar", "Export")
    val import = t("Importar", "Import")
    val nothingToExport = t("Não há favoritas para exportar.", "There are no favorites to export.")
    val exportFavorites = t("Exportar favoritas", "Export favorites")
    val importFavorites = t("Importar favoritas", "Import favorites")
    val exported = t("Favoritas exportadas.", "Favorites exported.")
    val couldNotSave = t("Não foi possível salvar o arquivo.", "Couldn't save the file.")
    val couldNotRead = t("Não foi possível ler o arquivo.", "Couldn't read the file.")
    val fileTooBig = t("O arquivo passa de 512 KB.", "The file is over 512 KB.")
    val emptyFile = t("O arquivo está vazio.", "The file is empty.")
    val notText = t("O arquivo não é texto.", "The file is not text.")
    val notJson = t("O arquivo não é um JSON de favoritas.", "The file is not a favorites JSON file.")
    val notCollection = t("Este arquivo não é uma coleção do Raddio.", "This file is not a Raddio collection.")
    val badVersion = t("A versão deste arquivo não é compatível.", "This file version is not compatible.")
    val noList = t("O arquivo não traz a lista de favoritas.", "The file has no favorites list.")
    val noFavorites = t("O arquivo não tem favoritas.", "The file has no favorites.")
    val badItem = t("O arquivo tem um item inválido.", "The file has an invalid item.")
    val failedValidation = t("Uma rádio do arquivo não passou na validação.", "A station in the file failed validation.")
    val insecureAddress = t("Uma rádio do arquivo não tem endereço seguro.", "A station in the file has no secure address.")
    val noUsable = t("O arquivo não tem favoritas utilizáveis.", "The file has no usable favorites.")

    fun tooMany(count: Int) = t("O arquivo tem mais de $count rádios.", "The file has more than $count stations.")
    val mobileData = t("Dados móveis", "Mobile data")
    val mergeSaved = t("Mesclar com as salvas", "Merge with saved")
    val replaceSaved = t("Substituir as salvas", "Replace saved")
    val savedReplaced = t("Salvas substituídas.", "Saved list replaced.")
    val nothingToMerge = t("Nada novo para mesclar.", "Nothing new to merge.")
    val close = t("Fechar", "Close")
    val playbackFailed = t("A transmissão falhou.", "Playback failed.")
    val shuffle = t("Aleatória", "Shuffle")
    val next = t("Próxima", "Next")
    val mediaVolume = t("Volume de mídia", "Media volume")
    val timerOff = t("Desligar", "Off")
    val searchCountry = t("Buscar país pelo nome", "Search for a country by name")
    val countryNameHint = t("Nome do país", "Country name")
    val allCountries = t("Todos os países", "All countries")
    val chooseCountryTitle = t("Escolher país", "Choose a country")
    val wifiOnlySnack = t("A preferência atual só toca no Wi-Fi.", "This preference only plays on Wi-Fi.")
    val removedSaved = t("Removida das salvas", "Removed from saved")
    val undo = t("Desfazer", "Undo")
    val mobileQuestion = t("Ouvir usando dados móveis?", "Play using mobile data?")
    val continueListen = t("Continuar", "Continue")
    val notNow = t("Agora não", "Not now")
    val offline = t(
        "Sem rede. Mostrando o que está salvo no aparelho.",
        "No network. Showing what's saved on this device.",
    )
    val genreUnknown = t("Estilo não informado", "Style not listed")
    val noOtherInSelection = t("Não há outra rádio nesta seleção.", "There's no other station in this selection.")
    val noOtherToPlay = t("Não há outra rádio para tocar.", "There's no other station to play.")
    val connecting = t("Conectando…", "Connecting…")
    val playbackChannel = t("Reprodução", "Playback")
    val playbackChannelBody = t("A rádio que está tocando", "The station that's playing")
    val interfaceLanguage = t("Idioma da interface", "Interface language")
    val ready = t("Pronta para ouvir", "Ready to play")
    val playingNow = t("Tocando agora", "Playing now")
    val paused = t("Pausada", "Paused")
    val failed = t("Falha na transmissão", "Playback failed")
    val mostPlayed = t("Mais clicadas", "Most played")
    val mostVoted = t("Mais votadas", "Most voted")
    val nameAz = t("Nome A–Z", "Name A–Z")

    val aboutBody = t(
        "O Raddio é gratuito, não pede conta e não coloca anúncio próprio. A programação, inclusive comerciais da emissora, continua com cada rádio. O app não baixa nem retransmite o áudio: o aparelho abre o endereço público da estação. Em Estilos dá para exigir qualidade e idioma. Em Favoritas dá para limitar a escuta nos dados móveis, exportar a coleção ou importar um arquivo JSON. A faixa só aparece quando o próprio stream informa artista e título. A coleção Sem comerciais reúne SomaFM e Radio Paradise, que declaram isso na página delas.",
        "Raddio is free, asks for no account, and inserts no ads of its own. The programming, including a station's own commercials, stays with each station. The app does not download or rebroadcast the audio: the device opens the station's public address. Styles can require quality and language. Favorites can limit listening on mobile data, export the collection, or import a JSON file. The track appears only when the stream itself sends artist and title. The Commercial-free collection gathers SomaFM and Radio Paradise, which say so on their own sites.",
    )
    val aboutCatalog = t(
        "Catálogo ao vivo do Radio Browser, com um snapshot de contingência de 26/08/2026 quando a rede falha. Cliques e votos são do diretório, não audiência do Raddio.",
        "Live catalog from Radio Browser, with a fallback snapshot from 08/26/2026 when the network fails. Plays and votes belong to the directory, not to a Raddio audience.",
    )
    val aboutPrivacy = t(
        "Favoritas, recentes e a última rádio ficam neste aparelho. Não há backup na nuvem. O arquivo exportado é a cópia que a pessoa guarda. Ouvir envia o pedido à emissora e, depois que o áudio começa, um clique anônimo ao diretório.",
        "Favorites, recent stations, and the last station stay on this device. There is no cloud backup. The exported file is the copy the person keeps. Playing sends the request to the station and, after the audio starts, one anonymous play to the directory.",
    )
    val aboutMap = t(
        "O mapa usa Natural Earth redistribuído pelo World Atlas. As fronteiras seguem essa fonte e não representam uma posição política. O país inicial é o Brasil, sem usar a localização do aparelho.",
        "The map uses Natural Earth as redistributed by World Atlas. Borders follow that source and are not a political position. The starting country is Brazil, without using the device location.",
    )

    fun trending(genre: String?) = if (genre == null) t("Em alta no mundo", "Trending worldwide") else t("Em alta em $genre", "Trending in $genre")

    fun stationCount(formatted: String) = t("$formatted rádios", "$formatted stations")

    fun commercialPlay(name: String) = t("Ouvir $name, sem comerciais", "Play $name, commercial-free")

    fun mapDescription(countryLabel: String) = t(
        "Mapa-múndi. País selecionado: $countryLabel. Use Escolher país para buscar pelo nome.",
        "World map. Selected country: $countryLabel. Use Choose a country to search by name.",
    )

    fun mobileSummary(label: String) = t("Dados móveis: $label", "Mobile data: $label")

    fun importTitle(count: Int) = if (count == 1) {
        t("Importar 1 rádio?", "Import 1 station?")
    } else {
        t("Importar $count rádios?", "Import $count stations?")
    }

    fun importDone(replace: Boolean, count: Int) = when {
        replace -> savedReplaced
        count == 0 -> nothingToMerge
        count == 1 -> t("1 rádio adicionada.", "1 station added.")
        else -> t("$count rádios adicionadas.", "$count stations added.")
    }

    fun playingElsewhere(name: String) = t("Tocando agora: $name", "Playing now: $name")

    fun pauseNamed(name: String) = t("Pausar $name", "Pause $name")

    fun playNamed(name: String) = t("Ouvir $name", "Play $name")

    fun cancelNamed(name: String) = t("Cancelar conexão com $name", "Cancel connecting to $name")

    fun retryNamed(name: String) = t("Tentar de novo $name", "Try $name again")

    fun detailsNamed(name: String) = t("Detalhes de $name", "Details for $name")

    fun removeNamed(name: String) = t("Remover $name das favoritas", "Remove $name from favorites")

    fun addNamed(name: String) = t("Adicionar $name às favoritas", "Add $name to favorites")

    fun timer(remainMs: Long?): String {
        if (remainMs == null) return t("Temporizador", "Sleep timer")
        val minutes = remainMs / 60000
        val seconds = ((remainMs / 1000) % 60).toString().padStart(2, '0')
        return t("Temporizador · $minutes:$seconds", "Sleep timer · $minutes:$seconds")
    }

    fun sortLabel(sort: Sort) = when (sort) {
        Sort.CLICKS -> mostPlayed
        Sort.VOTES -> mostVoted
        Sort.NAME -> nameAz
    }

    fun phase(phase: Phase) = when (phase) {
        Phase.Idle -> ready
        Phase.Connecting, Phase.Buffering -> connecting
        Phase.Playing -> playingNow
        Phase.Paused -> paused
        Phase.Error -> failed
    }

    fun failure(failure: StreamFailure) = when (failure) {
        StreamFailure.NETWORK -> t("Sem conexão com a emissora.", "No connection to the station.")
        StreamFailure.OFF_AIR -> t("A emissora está fora do ar.", "The station is off the air.")
        StreamFailure.TIMEOUT -> t("A emissora demorou demais para responder.", "The station took too long to answer.")
        StreamFailure.UNSUPPORTED -> t("Este aparelho não reproduz o formato.", "This device can't play the format.")
        StreamFailure.BAD_URL -> t("O endereço da transmissão não é seguro.", "The stream address is not secure.")
        StreamFailure.GENERIC -> playbackFailed
    }

    fun mobile(mode: MobileData) = when (mode) {
        MobileData.ALLOW -> t("Ouvir nos dados móveis", "Play on mobile data")
        MobileData.ASK -> t("Perguntar nos dados móveis", "Ask on mobile data")
        MobileData.WIFI_ONLY -> t("Só no Wi-Fi", "Wi-Fi only")
    }

    fun catalogSource(page: CatalogPage, snapshotDate: String): String = when {
        page.failed && page.stations.isEmpty() -> couldNotRefresh
        page.origin == CatalogOrigin.SNAPSHOT -> t("Ranking do catálogo de $snapshotDate", "Catalog ranking from $snapshotDate")
        page.origin == CatalogOrigin.CACHE -> t(
            "Não foi possível atualizar · mostrando catálogo de ${formatCatalogTime(page.updatedAt ?: 0L, lang)}",
            "Couldn't refresh · showing catalog from ${formatCatalogTime(page.updatedAt ?: 0L, lang)}",
        )
        else -> buildString {
            append(t("Cliques nas últimas 24 h do catálogo", "Plays in the last 24 h from the catalog"))
            page.updatedAt?.let { append(t(" · atualizado ", " · updated ")).append(formatCatalogTime(it, lang)) }
            if (page.partial) append(t(" · amostra por tags, não é a lista completa", " · sample by tags, not the full list"))
        }
    }

    fun contentLanguage(code: String?) = when (code) {
        "pt" -> portuguese
        "en" -> english
        "es" -> spanish
        null -> all
        else -> all
    }
}
