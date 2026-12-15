package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.example.data.remote.sports.SportMatchParser
import com.example.data.remote.sports.SportsMatchArtworkClient
import com.example.domain.model.Channel
import com.example.domain.model.SportBroadcaster
import com.example.domain.model.SportCategory
import com.example.ui.home.HomeDashboardAggregator
import com.example.ui.home.SportBroadcasterChannelStage
import com.example.ui.home.SportLiveMatchStage
import com.example.ui.theme.AetherTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SportMatchParserAndCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun parsesDaznSkyPrimeMlsComoTvAndForeignMatches() {
        val dazn = SportMatchParser.parseMatch(
            programTitle = "Serie A Enilive: Lazio - Roma",
            channelName = "IT: DAZN 1 HD",
            categoryName = "IT | SPORT"
        )
        assertNotNull(dazn)
        assertEquals(SportBroadcaster.DAZN, dazn!!.broadcaster)
        assertEquals("Lazio", dazn.homeSearchQuery)
        assertEquals("AS Roma", dazn.awaySearchQuery)
        assertEquals("SERIE A", dazn.competitionLabel)

        val sky = SportMatchParser.parseMatch(
            programTitle = "Sunderland - Forest",
            channelName = "Sky Sport Calcio FHD",
            categoryName = "SKY SPORT"
        )
        assertNotNull(sky)
        assertEquals(SportBroadcaster.SKY, sky!!.broadcaster)
        assertEquals("Sunderland", sky.homeSearchQuery)
        assertEquals("Nottingham Forest", sky.awaySearchQuery)
        assertEquals("PREMIER LEAGUE", sky.competitionLabel)

        val prime = SportMatchParser.parseMatch(
            programTitle = "Inter - Arsenal",
            channelName = "Prime Video Sport 1",
            categoryName = "PRIME VIDEO"
        )
        assertNotNull(prime)
        assertEquals(SportBroadcaster.PRIME_VIDEO, prime!!.broadcaster)
        assertEquals("Inter Milan", prime.homeSearchQuery)
        assertEquals("Arsenal", prime.awaySearchQuery)
        assertEquals("CHAMPIONS", prime.competitionLabel)

        val mls = SportMatchParser.parseMatch(
            programTitle = "Inter Miami vs LAFC",
            channelName = "Apple TV+ MLS 1",
            categoryName = "MLS SEASON PASS"
        )
        assertNotNull(mls)
        assertEquals(SportBroadcaster.APPLE_TV_MLS, mls!!.broadcaster)
        assertEquals("Inter Miami", mls.homeSearchQuery)
        assertEquals("Los Angeles FC", mls.awaySearchQuery)
        assertEquals("MLS", mls.competitionLabel)

        val como = SportMatchParser.parseMatch(
            programTitle = "Celtic - Rangers",
            channelName = "Como TV 1 HD",
            categoryName = "COMO TV"
        )
        assertNotNull(como)
        assertEquals(SportBroadcaster.COMO_TV, como!!.broadcaster)
        assertEquals("Celtic", como.homeSearchQuery)
        assertEquals("Rangers", como.awaySearchQuery)
        assertEquals("SCOTTISH PREM", como.competitionLabel)

        val foreign = SportMatchParser.parseMatch(
            programTitle = null,
            channelName = "NL: Ziggo Sport | Ajax - PSV",
            categoryName = "STRANIERI SPORT"
        )
        assertNotNull(foreign)
        assertEquals(SportBroadcaster.FOREIGN_SPORT, foreign!!.broadcaster)
        assertEquals("ZIGGO", foreign.broadcasterLabel)
        assertEquals("Ajax", foreign.homeSearchQuery)
        assertEquals("PSV", foreign.awaySearchQuery)
        assertEquals("EREDIVISIE", foreign.competitionLabel)

        val tnt = SportMatchParser.parseMatch(
            programTitle = "Liverpool vs Chelsea (20:45)",
            channelName = "UK: TNT Sports 1 UHD",
            categoryName = "UK SPORT"
        )
        assertNotNull(tnt)
        assertEquals(SportBroadcaster.TNT_SPORTS, tnt!!.broadcaster)
        assertEquals("PREMIER LEAGUE", tnt.competitionLabel)
    }

    @Test
    fun ignoresNonMatchStudioAndMotorsportShows() {
        assertNull(
            SportMatchParser.parseMatch(
                programTitle = "Sky Sport 24 - Edizione Sera",
                channelName = "Sky Sport 24 HD"
            )
        )
        assertNull(
            SportMatchParser.parseMatch(
                programTitle = "Formula 1: GP d'Italia - Qualifiche",
                channelName = "Sky Sport F1 HD"
            )
        )
        assertNull(
            SportMatchParser.parseMatch(
                programTitle = "MotoGP - Qualifiche",
                channelName = "Sky Sport MotoGP HD"
            )
        )
        assertNull(
            SportMatchParser.parseMatch(
                programTitle = "Sci Alpino - Slalom Gigante",
                channelName = "Eurosport 1 HD"
            )
        )
        assertNull(
            SportMatchParser.parseMatch(
                programTitle = "BordoCam - Episodio 4",
                channelName = "DAZN 1 HD"
            )
        )
        assertNull(
            SportMatchParser.parseMatch(
                programTitle = "Inter - La storia",
                channelName = "Sky Sport Calcio"
            )
        )
        assertNull(
            SportMatchParser.parseMatch(
                programTitle = "DAZN - Serie A Show",
                channelName = "DAZN 1 HD"
            )
        )
        assertNull(
            SportMatchParser.parseMatch(
                programTitle = "Cash or Trash - Chi offre di più",
                channelName = "Nove HD"
            )
        )
        assertNull(
            SportMatchParser.parseMatch(
                programTitle = "Calciomercato - L'Originale",
                channelName = "Sky Sport Calcio"
            )
        )
    }

    @Test
    fun aggregatorRecognizesPrimeMlsComoTvAndForeignSportsChannels() {
        val channels = listOf(
            sampleChannel("p1", "Prime Video Sport 1", "PRIME"),
            sampleChannel("m1", "Apple TV+ MLS 2", "USA"),
            sampleChannel("c1", "Como TV 1", "ITALIA"),
            sampleChannel("f1", "NL: Ziggo Sport 1", "STRANIERI")
        )
        channels.forEach { ch ->
            assertTrue("Expected ${ch.name} to be recognized as sports channel", HomeDashboardAggregator.isSportsChannel(ch))
        }
    }

    @Test
    fun theSportsDbLeagueAndTeamParsersExtractOfficialCrestsAndLeagueLogos() {
        val client = SportsMatchArtworkClient(theSportsDbKeyProvider = { "123" })
        assertEquals("123", client.activeTheSportsDbKey())

        assertEquals("4332", client.resolveTheSportsDbLeagueSpec("SERIE A")?.leagueId)
        assertEquals("4394", client.resolveTheSportsDbLeagueSpec("SERIE B")?.leagueId)
        assertEquals("4506", client.resolveTheSportsDbLeagueSpec("COPPA ITALIA")?.leagueId)
        assertEquals("4328", client.resolveTheSportsDbLeagueSpec("PREMIER LEAGUE")?.leagueId)
        assertEquals("4329", client.resolveTheSportsDbLeagueSpec("CHAMPIONSHIP")?.leagueId)
        assertEquals("4480", client.resolveTheSportsDbLeagueSpec("CHAMPIONS")?.leagueId)
        assertEquals("4346", client.resolveTheSportsDbLeagueSpec("MLS")?.leagueId)
        assertEquals("4433", client.resolveTheSportsDbLeagueSpec("LBA BASKET", sportCategory = SportCategory.BASKETBALL)?.leagueId)

        val leagueJson = """
            {
              "leagues": [
                {
                  "idLeague": "4332",
                  "strLeague": "Italian Serie A",
                  "strSport": "Soccer",
                  "strBadge": "https://r2.thesportsdb.com/images/media/league/badge/67q3q21679951383.png"
                }
              ]
            }
        """.trimIndent()
        val parsedLeague = client.parseTheSportsDbLeagueBadgeInfo(leagueJson, SportCategory.FOOTBALL)
        assertNotNull(parsedLeague)
        assertEquals("4332", parsedLeague!!.first)
        assertEquals("https://r2.thesportsdb.com/images/media/league/badge/67q3q21679951383.png", parsedLeague.second)
        // Strict strSport isolation: Soccer league JSON must NOT match Basketball
        assertNull(client.parseTheSportsDbLeagueBadgeInfo(leagueJson, SportCategory.BASKETBALL))

        val teamsJson = """
            {
              "teams": [
                {
                  "idTeam": "133682",
                  "strTeam": "Torino",
                  "strTeamAlternate": "Torino FC, Torino Calcio",
                  "strTeamShort": "TOR",
                  "strSport": "Soccer",
                  "idLeague": "4332",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/torino.png",
                  "strStadiumThumb": "https://r2.thesportsdb.com/images/media/team/stadium/torino.jpg"
                },
                {
                  "idTeam": "133720",
                  "strTeam": "Nottingham Forest",
                  "strTeamAlternate": "Nott'm Forest",
                  "strTeamShort": "NFO",
                  "strSport": "Soccer",
                  "idLeague": "4328",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/forest.png",
                  "strStadiumThumb": "https://r2.thesportsdb.com/images/media/team/stadium/forest.jpg"
                },
                {
                  "idTeam": "133603",
                  "strTeam": "Sunderland",
                  "strTeamAlternate": "Sunderland AFC",
                  "strTeamShort": "SUN",
                  "strSport": "Soccer",
                  "idLeague": "4329",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/sunderland.png"
                },
                {
                  "idTeam": "133667",
                  "strTeam": "AC Milan",
                  "strTeamAlternate": "Milan",
                  "strSport": "Soccer",
                  "idLeague": "4332",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/acmilan.png"
                },
                {
                  "idTeam": "133681",
                  "strTeam": "Inter Milan",
                  "strTeamAlternate": "Internazionale, FC Inter",
                  "strSport": "Soccer",
                  "idLeague": "4332",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/inter.png"
                }
              ]
            }
        """.trimIndent()

        assertEquals(5, client.parseTheSportsDbTeamsJson(teamsJson, SportCategory.FOOTBALL))
        val torino = client.findInTeamIndex("Torino", "Torino FC")
        assertNotNull(torino)
        assertEquals("https://r2.thesportsdb.com/images/media/team/badge/torino.png", torino!!.badgeUrl)
        assertEquals("https://r2.thesportsdb.com/images/media/team/stadium/torino.jpg", torino.stadiumUrl)

        val forest = client.findInTeamIndex("Nottingham Forest", "Nott'm Forest")
        assertNotNull(forest)
        assertEquals("https://r2.thesportsdb.com/images/media/team/badge/forest.png", forest!!.badgeUrl)

        val sunderland = client.findInTeamIndex("Sunderland", "Sunderland AFC")
        assertNotNull(sunderland)
        assertEquals("https://r2.thesportsdb.com/images/media/team/badge/sunderland.png", sunderland!!.badgeUrl)

        // Milan vs Inter Milan MUST resolve to their respective crests without collision
        val acMilan = client.findInTeamIndex("Milan", "AC Milan")
        assertNotNull(acMilan)
        assertEquals("https://r2.thesportsdb.com/images/media/team/badge/acmilan.png", acMilan!!.badgeUrl)
        val interMilan = client.findInTeamIndex("Inter Milan", "Inter")
        assertNotNull(interMilan)
        assertEquals("https://r2.thesportsdb.com/images/media/team/badge/inter.png", interMilan!!.badgeUrl)
    }

    @Test
    fun espnParserExtractsTeamCrestsAndOfficialCompetitionLogos() {
        val client = SportsMatchArtworkClient(theSportsDbKeyProvider = { "123" })
        val teamsJson = """
            {
              "sports": [{
                "leagues": [{
                  "slug": "ita.1",
                  "teams": [{
                    "team": {
                      "displayName": "Lazio",
                      "shortDisplayName": "Lazio",
                      "abbreviation": "LAZ",
                      "color": "87D8F7",
                      "alternateColor": "FFFFFF",
                      "logos": [
                        { "href": "https://a.espncdn.com/i/teamlogos/soccer/500/112.png", "rel": ["full", "default"] }
                      ]
                    }
                  }]
                }]
              }]
            }
        """.trimIndent()
        val sbJson = """
            {
              "leagues": [{
                "slug": "eng.1",
                "logos": [
                  { "href": "https://a.espncdn.com/i/leaguelogos/soccer/500/23.png", "rel": ["full", "default"] },
                  { "href": "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/23.png", "rel": ["full", "dark"] }
                ]
              }]
            }
        """.trimIndent()
        assertEquals(1, client.parseEspnTeamsJson("ita.1", teamsJson))
        assertTrue(client.parseEspnScoreboardJson(sbJson, "eng.1"))

        val instantPl = SportsMatchArtworkClient.instantCompetitionBadges("PREMIER LEAGUE")
        assertEquals("https://a.espncdn.com/i/leaguelogos/soccer/500/23.png", instantPl.lightBgUrl)
        assertEquals("https://a.espncdn.com/i/leaguelogos/soccer/500-dark/23.png", instantPl.darkBgUrl)

        // No api-sports.io URLs anywhere in instantCompetitionBadges
        val instantSerieA = SportsMatchArtworkClient.instantCompetitionBadges("SERIE A")
        assertTrue(!instantSerieA.lightBgUrl.contains("api-sports.io"))
    }

    @Test
    fun strictTeamMatchingRejectsRandomYouthAndWrongSportTeamsInTheSportsDb() {
        val client = SportsMatchArtworkClient(theSportsDbKeyProvider = { "123" })

        val torinoMatch = SportMatchParser.parseMatch("Torino FC - Nott'm Forest", "DAZN 1 HD")
        assertNotNull(torinoMatch)
        assertEquals("Torino", torinoMatch!!.homeSearchQuery)
        assertEquals("Nottingham Forest", torinoMatch.awaySearchQuery)

        // Unknown, youth, women, or wrong-sport teams MUST return null — NEVER a random club logo
        val unrelatedSearchJson = """
            {
              "teams": [
                {
                  "idTeam": "133604",
                  "strTeam": "Arsenal",
                  "strSport": "Soccer",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/arsenal.png"
                },
                {
                  "idTeam": "9991",
                  "strTeam": "Torino Women",
                  "strSport": "Soccer",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/torinowomen.png"
                },
                {
                  "idTeam": "9992",
                  "strTeam": "Torino U19",
                  "strSport": "Soccer",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/torinou19.png"
                },
                {
                  "idTeam": "9993",
                  "strTeam": "Torino",
                  "strSport": "Basketball",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/torinobasket.png"
                }
              ]
            }
        """.trimIndent()
        assertNull(client.parseTheSportsDbTeamSearchMatch("Carrarese", unrelatedSearchJson, SportCategory.FOOTBALL))
        assertNull(client.parseTheSportsDbTeamSearchMatch("Torino", unrelatedSearchJson, SportCategory.FOOTBALL))

        val exactSearchJson = """
            {
              "teams": [
                {
                  "idTeam": "133682",
                  "strTeam": "Torino",
                  "strSport": "Soccer",
                  "idLeague": "4332",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/torino.png"
                }
              ]
            }
        """.trimIndent()
        val matchedTorino = client.parseTheSportsDbTeamSearchMatch("Torino", exactSearchJson, SportCategory.FOOTBALL)
        assertNotNull(matchedTorino)
        assertEquals("https://r2.thesportsdb.com/images/media/team/badge/torino.png", matchedTorino!!.badgeUrl)
    }

    @Test
    fun rendersDaznSplitCardAndSkyBroadcastCardWithPlaylistChannelAndOfficialCompetitionLogos() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val localPngUri = "android.resource://${context.packageName}/${R.drawable.img_aether_icon}"

        val daznChannel = sampleChannel(
            id = "dazn1",
            name = "DAZN 1",
            category = "SPORT",
            logoUrl = localPngUri
        )
        val daznMatch = SportMatchParser.parseMatch("Serie A: Lazio - Roma", daznChannel.name)!!
        val daznArtwork = com.example.domain.model.SportMatchArtwork(
            matchKey = "dazn1",
            match = daznMatch,
            homeBadgeUrl = localPngUri,
            awayBadgeUrl = localPngUri,
            competitionBadgeUrl = localPngUri
        )

        val skyChannel = sampleChannel(
            id = "sky1",
            name = "Sky Sport Calcio",
            category = "SKY SPORT",
            logoUrl = localPngUri
        )
        val skyMatch = SportMatchParser.parseMatch("Sunderland - Forest", skyChannel.name)!!
        val skyArtwork = com.example.domain.model.SportMatchArtwork(
            matchKey = "sky1",
            match = skyMatch,
            homeBadgeUrl = localPngUri,
            awayBadgeUrl = localPngUri,
            competitionBadgeUrl = localPngUri,
            competitionDarkBadgeUrl = localPngUri
        )

        composeRule.setContent {
            AetherTheme {
                androidx.compose.foundation.layout.Column {
                    SportLiveMatchStage(
                        channel = daznChannel,
                        match = daznMatch,
                        artwork = daznArtwork,
                        isLiveNow = true,
                        timeLabel = "20:45",
                        progress = 0.55f,
                        focused = false,
                        stageHeight = 146.dp,
                        isWide = true
                    )
                    SportLiveMatchStage(
                        channel = skyChannel,
                        match = skyMatch,
                        artwork = skyArtwork,
                        isLiveNow = false,
                        timeLabel = "21:00",
                        progress = 0f,
                        focused = false,
                        stageHeight = 146.dp,
                        isWide = true
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_sport_match_stage_dazn1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sport_center_tile_dazn1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sport_center_competition_logo_dazn1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sport_home_crest_dazn1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sport_away_crest_dazn1").assertIsDisplayed()
        // Top-right playlist channel logos MUST be completely removed
        composeRule.onNodeWithTag("home_sport_channel_logo_dazn1").assertDoesNotExist()
        composeRule.onNodeWithText("DAZN").assertDoesNotExist()

        composeRule.onNodeWithTag("home_sport_match_stage_sky1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sport_network_league_lockup_sky1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sport_network_competition_logo_sky1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sport_home_crest_sky1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sport_away_crest_sky1").assertIsDisplayed()
        // Top-right playlist channel logos MUST be completely removed
        composeRule.onNodeWithTag("home_sport_channel_logo_sky1").assertDoesNotExist()
        composeRule.onNodeWithText("Premier").assertDoesNotExist()
        composeRule.onNodeWithText("21:00").assertIsDisplayed()
    }

    @Test
    fun parsesSerieBBelgianProLeagueEredivisieAndAllOtherSports() {
        val serieB = SportMatchParser.parseMatch(
            programTitle = "Serie BKT 2025/26 - 30ª giornata: Palermo - Bari",
            channelName = "DAZN 2 HD",
            categoryName = "SPORT"
        )
        assertNotNull(serieB)
        assertEquals("SERIE B", serieB!!.competitionLabel)
        assertEquals(SportCategory.FOOTBALL, serieB.sportCategory)
        assertEquals("Palermo", serieB.homeSearchQuery)
        assertEquals("Bari", serieB.awaySearchQuery)

        val serieBNoPrefix = SportMatchParser.parseMatch(
            programTitle = "Sampdoria - Spezia",
            channelName = "DAZN 3",
            categoryName = "SPORT"
        )
        assertNotNull(serieBNoPrefix)
        assertEquals("SERIE B", serieBNoPrefix!!.competitionLabel)

        val belgium = SportMatchParser.parseMatch(
            programTitle = "Sint-Truiden - Genk",
            channelName = "BE: DAZN Pro League 1",
            categoryName = "BELGIO SPORT"
        )
        assertNotNull(belgium)
        assertEquals("PRO LEAGUE", belgium!!.competitionLabel)
        assertEquals(SportCategory.FOOTBALL, belgium.sportCategory)
        assertEquals("Sint-Truiden", belgium.homeSearchQuery)
        assertEquals("Genk", belgium.awaySearchQuery)

        val belgiumNoHint = SportMatchParser.parseMatch(
            programTitle = "Club Brugge - Anderlecht",
            channelName = "DAZN 4 HD",
            categoryName = "SPORT"
        )
        assertNotNull(belgiumNoHint)
        assertEquals("PRO LEAGUE", belgiumNoHint!!.competitionLabel)

        val eredivisie = SportMatchParser.parseMatch(
            programTitle = "NEC - Heerenveen",
            channelName = "ESPN 1 NL",
            categoryName = "SPORT"
        )
        assertNotNull(eredivisie)
        assertEquals("EREDIVISIE", eredivisie!!.competitionLabel)
        assertEquals(SportCategory.FOOTBALL, eredivisie.sportCategory)

        val nba = SportMatchParser.parseMatch(
            programTitle = "Los Angeles Lakers - Boston Celtics",
            channelName = "Sky Sport NBA HD",
            categoryName = "SKY SPORT"
        )
        assertNotNull(nba)
        assertEquals("NBA", nba!!.competitionLabel)
        assertEquals(SportCategory.BASKETBALL, nba.sportCategory)

        val lba = SportMatchParser.parseMatch(
            programTitle = "Olimpia Milano - Virtus Bologna",
            channelName = "DAZN Basket 1",
            categoryName = "SPORT"
        )
        assertNotNull(lba)
        assertEquals("LBA BASKET", lba!!.competitionLabel)
        assertEquals(SportCategory.BASKETBALL, lba.sportCategory)

        val volley = SportMatchParser.parseMatch(
            programTitle = "SuperLega Volley: Perugia - Trentino",
            channelName = "DAZN Volley",
            categoryName = "SPORT"
        )
        assertNotNull(volley)
        assertEquals("SUPERLEGA VOLLEY", volley!!.competitionLabel)
        assertEquals(SportCategory.VOLLEYBALL, volley.sportCategory)

        val rugby = SportMatchParser.parseMatch(
            programTitle = "URC: Benetton Treviso - Leinster",
            channelName = "Sky Sport Arena",
            categoryName = "SKY SPORT"
        )
        assertNotNull(rugby)
        assertEquals("URC RUGBY", rugby!!.competitionLabel)
        assertEquals(SportCategory.RUGBY, rugby.sportCategory)

        val nfl = SportMatchParser.parseMatch(
            programTitle = "Kansas City Chiefs - Buffalo Bills",
            channelName = "DAZN NFL",
            categoryName = "SPORT"
        )
        assertNotNull(nfl)
        assertEquals("NFL", nfl!!.competitionLabel)
        assertEquals(SportCategory.AMERICAN_FOOTBALL, nfl.sportCategory)

        val nhl = SportMatchParser.parseMatch(
            programTitle = "Boston Bruins - Toronto Maple Leafs",
            channelName = "Sky Sport Max",
            categoryName = "SPORT"
        )
        assertNotNull(nhl)
        assertEquals("NHL", nhl!!.competitionLabel)
        assertEquals(SportCategory.HOCKEY, nhl.sportCategory)

        val mlb = SportMatchParser.parseMatch(
            programTitle = "New York Yankees - Los Angeles Dodgers",
            channelName = "Sky Sport Uno",
            categoryName = "SPORT"
        )
        assertNotNull(mlb)
        assertEquals("MLB", mlb!!.competitionLabel)
        assertEquals(SportCategory.BASEBALL, mlb.sportCategory)
    }

    @Test
    fun instantOfficialCompetitionLogosUseEspnCdnAndTheSportsDbLeagueSpecsCoverAllSports() {
        val client = SportsMatchArtworkClient(theSportsDbKeyProvider = { "123" })
        assertEquals("4394", client.resolveTheSportsDbLeagueSpec("SERIE B")?.leagueId)
        assertEquals("4338", client.resolveTheSportsDbLeagueSpec("PRO LEAGUE")?.leagueId)
        assertEquals("4337", client.resolveTheSportsDbLeagueSpec("EREDIVISIE")?.leagueId)
        assertEquals("4546", client.resolveTheSportsDbLeagueSpec("EUROLEGA", sportCategory = SportCategory.BASKETBALL)?.leagueId)
        assertEquals("4433", client.resolveTheSportsDbLeagueSpec("LBA BASKET", sportCategory = SportCategory.BASKETBALL)?.leagueId)
        assertEquals("4714", client.resolveTheSportsDbLeagueSpec("6 NAZIONI", sportCategory = SportCategory.RUGBY)?.leagueId)
        assertEquals("4446", client.resolveTheSportsDbLeagueSpec("URC RUGBY", sportCategory = SportCategory.RUGBY)?.leagueId)
        assertEquals("4973", client.resolveTheSportsDbLeagueSpec("EHF HANDBALL", sportCategory = SportCategory.HANDBALL)?.leagueId)

        assertTrue(SportsMatchArtworkClient.instantCompetitionBadges("NBA", sportCategory = SportCategory.BASKETBALL).lightBgUrl.isNotBlank())
        assertTrue(SportsMatchArtworkClient.instantCompetitionBadges("NFL", sportCategory = SportCategory.AMERICAN_FOOTBALL).lightBgUrl.isNotBlank())
        assertTrue(SportsMatchArtworkClient.instantCompetitionBadges("NHL", sportCategory = SportCategory.HOCKEY).lightBgUrl.isNotBlank())
        assertTrue(SportsMatchArtworkClient.instantCompetitionBadges("MLB", sportCategory = SportCategory.BASEBALL).lightBgUrl.isNotBlank())
        assertTrue(SportsMatchArtworkClient.instantCompetitionBadges("FORMULA 1", sportCategory = SportCategory.MOTORSPORT).lightBgUrl.isNotBlank())
        assertTrue(SportsMatchArtworkClient.instantCompetitionBadges("UFC", sportCategory = SportCategory.COMBAT).lightBgUrl.isNotBlank())
    }

    @Test
    fun parsesMultiSportTheSportsDbTeamsAndDailyEventsWithStrictSportIsolation() {
        val client = SportsMatchArtworkClient(theSportsDbKeyProvider = { "123" })

        val basketTeamsJson = """
            {
              "teams": [
                {
                  "idTeam": "136001",
                  "strTeam": "Olimpia Milano",
                  "strTeamAlternate": "EA7 Milano, Armani Milano",
                  "strSport": "Basketball",
                  "idLeague": "4433",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/olimpia.png"
                },
                {
                  "idTeam": "136002",
                  "strTeam": "Virtus Bologna",
                  "strSport": "Basketball",
                  "idLeague": "4433",
                  "strBadge": "https://r2.thesportsdb.com/images/media/team/badge/virtus.png"
                }
              ]
            }
        """.trimIndent()
        assertEquals(
            2,
            client.parseTheSportsDbTeamsJson(
                jsonBody = basketTeamsJson,
                sport = SportCategory.BASKETBALL,
                leagueBadgeUrl = "https://r2.thesportsdb.com/images/media/league/badge/lba.png"
            )
        )
        val milano = client.findInTeamIndex("Olimpia Milano", "EA7 Milano", SportCategory.BASKETBALL)
        assertNotNull(milano)
        assertEquals("https://r2.thesportsdb.com/images/media/team/badge/olimpia.png", milano!!.badgeUrl)
        assertEquals("https://r2.thesportsdb.com/images/media/league/badge/lba.png", milano.leagueBadgeUrl)

        val dailyEventsJson = """
            {
              "events": [
                {
                  "idEvent": "2001",
                  "strSport": "Soccer",
                  "idLeague": "4338",
                  "strLeague": "Belgian Pro League",
                  "strLeagueBadge": "https://r2.thesportsdb.com/images/media/league/badge/belgium.png",
                  "strHomeTeam": "Club Brugge KV",
                  "strAwayTeam": "Anderlecht",
                  "strHomeTeamBadge": "https://r2.thesportsdb.com/images/media/team/badge/brugge.png",
                  "strAwayTeamBadge": "https://r2.thesportsdb.com/images/media/team/badge/anderlecht.png"
                },
                {
                  "idEvent": "2002",
                  "strSport": "Basketball",
                  "idLeague": "4387",
                  "strLeague": "NBA",
                  "strLeagueBadge": "https://r2.thesportsdb.com/images/media/league/badge/nba.png",
                  "strHomeTeam": "Boston Celtics",
                  "strAwayTeam": "Miami Heat",
                  "strHomeTeamBadge": "https://r2.thesportsdb.com/images/media/team/badge/celtics.png",
                  "strAwayTeamBadge": "https://r2.thesportsdb.com/images/media/team/badge/heat.png"
                }
              ]
            }
        """.trimIndent()
        // Only the Soccer event (2 teams) should be indexed when parsing Football; NBA Basketball event is strictly ignored
        assertEquals(2, client.parseTheSportsDbDailyEventsJson(dailyEventsJson, SportCategory.FOOTBALL))
        val brugge = client.findInTeamIndex("Club Brugge", "Club Brugge KV", SportCategory.FOOTBALL)
        assertNotNull(brugge)
        assertEquals("https://r2.thesportsdb.com/images/media/team/badge/brugge.png", brugge!!.badgeUrl)
        assertEquals("https://r2.thesportsdb.com/images/media/league/badge/belgium.png", brugge.leagueBadgeUrl)

        // Sport isolation: Basketball query must NOT match Football team, Football query must NOT match Basketball team
        assertNull(client.findInTeamIndex("Club Brugge", "Club Brugge", SportCategory.BASKETBALL))
        assertNull(client.findInTeamIndex("Boston Celtics", "Boston Celtics", SportCategory.FOOTBALL))
    }

    @Test
    fun broadcasterStageShowsOfficialCompetitionLogoWithoutTopRightChannelLogo() {
        val f1Channel = sampleChannel(
            id = "f1_ch",
            name = "Sky Sport F1 HD",
            category = "SKY SPORT",
            logoUrl = "https://example.com/skyf1.png"
        )
        composeRule.setContent {
            AetherTheme {
                SportBroadcasterChannelStage(
                    channel = f1Channel,
                    broadcaster = SportBroadcaster.SKY,
                    competitionLabel = "FORMULA 1",
                    badgeText = "LIVE",
                    isLiveNow = true,
                    progress = 0.4f,
                    focused = false,
                    stageHeight = 146.dp
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_sport_broadcaster_competition_logo_f1_ch").assertIsDisplayed()
        composeRule.onNodeWithTag("home_sport_channel_logo_f1_ch").assertDoesNotExist()
    }

    private fun sampleChannel(
        id: String,
        name: String,
        category: String,
        logoUrl: String = ""
    ): Channel {
        return Channel(
            id = kotlin.math.abs(id.hashCode()).toLong(),
            profileId = 1L,
            streamId = id,
            name = name,
            categoryId = "cat",
            categoryName = category,
            logoUrl = logoUrl,
            streamUrl = "http://example.com/$id.ts",
            epgChannelId = id
        )
    }
}
