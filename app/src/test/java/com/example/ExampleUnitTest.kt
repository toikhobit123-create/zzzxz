package com.example

import com.example.data.local.entity.ChampionLoadoutEntity
import com.example.data.repository.GameRepository
import com.example.engine.CombatEngine
import com.example.engine.CombatPhase
import com.example.engine.CombatState
import com.example.engine.EnemyAIController
import com.example.engine.PriorityHolder
import com.example.model.AdventureCatalog
import com.example.model.CardCatalog
import com.example.model.ChampionLoadout
import com.example.model.DeckCardEntry
import com.example.model.HandCardInstance
import com.example.model.ItemCategory
import com.example.model.ItemTemplate
import com.example.model.Keyword
import com.example.model.NodeType
import com.example.model.Rarity
import com.example.model.RunState
import com.example.model.UnitOnBoard
import com.example.ui.components.cardPortraitRes
import com.example.viewmodel.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExampleUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `combat engine enforces keyword blocking rules for Elusive Fearsome and Brash`() {
        val elusiveAttacker = UnitOnBoard(
            instanceId = "a1",
            template = CardCatalog.getCard("card_sumpworks_mapper"),
            ownerIsPlayer = true,
            power = 1,
            health = 1,
            maxHealth = 1,
            keywords = setOf(Keyword.ELUSIVE)
        )
        val normalBlocker = UnitOnBoard(
            instanceId = "b1",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 2,
            health = 2,
            maxHealth = 2,
            keywords = setOf(Keyword.TOUGH)
        )
        val sharpsightBlocker = UnitOnBoard(
            instanceId = "b2",
            template = CardCatalog.getCard("card_brightsteel_protector"),
            ownerIsPlayer = false,
            power = 3,
            health = 2,
            maxHealth = 2,
            keywords = setOf(Keyword.SHARPSIGHT)
        )
        val brashAttacker = UnitOnBoard(
            instanceId = "a2",
            template = CardCatalog.getCard("card_ashe"),
            ownerIsPlayer = true,
            power = 5,
            health = 3,
            maxHealth = 3,
            keywords = setOf(Keyword.BRASH)
        )

        assertFalse(normalBlocker.canBlockAttacker(elusiveAttacker))
        assertTrue(sharpsightBlocker.canBlockAttacker(elusiveAttacker))
        // Brash requires 3+ Health to block
        assertFalse(normalBlocker.canBlockAttacker(brashAttacker))
    }

    @Test
    fun `combat engine resolves Overwhelm Quick Attack and Deathless accurately`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }
        val attacker = UnitOnBoard(
            instanceId = "atk_1",
            template = CardCatalog.getCard("card_ruthless_raider"),
            ownerIsPlayer = true,
            power = 5,
            health = 3,
            maxHealth = 3,
            keywords = setOf(Keyword.OVERWHELM, Keyword.QUICK_ATTACK)
        )
        val deathlessDefender = UnitOnBoard(
            instanceId = "def_1",
            template = CardCatalog.getCard("card_rekindled_knight"),
            ownerIsPlayer = false,
            power = 3,
            health = 2,
            maxHealth = 2,
            keywords = setOf(Keyword.DEATHLESS),
            hasDeathless = true
        )

        val initialState = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_jinx",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 15,
            enemyMaxHp = 15,
            playerBoard = listOf(attacker),
            enemyBoard = listOf(deathlessDefender),
            phase = CombatPhase.COMBAT_DECLARE_ATTACK_PHASE,
            attackingUnitIds = listOf("atk_1")
        )

        val afterDeclare = CombatEngine.commitPlayerAttack(initialState)
        assertEquals(CombatPhase.COMBAT_DECLARE_BLOCK_PHASE, afterDeclare.phase)
        assertEquals(PriorityHolder.ENEMY, afterDeclare.priorityHolder)

        val afterBlock = EnemyAIController.executeTurn(afterDeclare)
        assertTrue(afterBlock.blockCommitted)
        assertEquals(PriorityHolder.PLAYER, afterBlock.priorityHolder)

        val afterAttack = CombatEngine.passPriority(afterBlock)
        // Quick Attack kills defender before return strike -> attacker unharmed
        assertEquals(3, afterAttack.playerBoard.first().health)
        // Overwhelm deals 5 - 2 = 3 excess damage to enemy Nexus (15 -> 12)
        assertEquals(12, afterAttack.enemyNexusHp)
        // Deathless revives defender with 1 HP and Stunned
        assertEquals(1, afterAttack.enemyBoard.size)
        assertEquals(1, afterAttack.enemyBoard.first().health)
        assertTrue(afterAttack.enemyBoard.first().isStunned)
        assertFalse(afterAttack.enemyBoard.first().hasDeathless)
    }

    @Test
    fun `playing Burst spell with Spellslinger and Suppression calculates effective cost and resolves immediately`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }
        val burstCard = HandCardInstance(
            instanceId = "hc_1",
            template = CardCatalog.getCard("card_prismatic_barrier"), // base cost 2
            effectiveCost = 2
        )
        val ally = UnitOnBoard(
            instanceId = "u_1",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = true,
            power = 2,
            health = 2,
            maxHealth = 2,
            keywords = emptySet()
        )
        val state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_lux",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = listOf(CardCatalog.getPower("pow_spellslinger")),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 15,
            enemyMaxHp = 15,
            playerMana = 1,
            playerSpellMana = 0,
            playerHand = listOf(burstCard),
            playerBoard = listOf(ally)
        )

        assertEquals(1, state.effectivePlayCost(burstCard))
        assertTrue(state.canPlayCard(burstCard))

        val afterPlay = CombatEngine.playCardFromHand(state, "hc_1")
        assertEquals(0, afterPlay.playerMana)
        assertTrue(afterPlay.playerBoard.first().hasBarrier)
        // Lux 1★ grants +1|+1 when casting a spell
        assertEquals(3, afterPlay.playerBoard.first().power)
        assertEquals(3, afterPlay.playerBoard.first().health)
    }

    @Test
    fun `viewModel manages adventure launch DAG node progression and healer restoration`() = runTest {
        val repo = GameRepository(FakeGameDao(), testDispatcher)
        repo.ensureSeeded()
        val vm = GameViewModel(repo)
        advanceUntilIdle()

        vm.startAdventure("adv_demacia_outskirts")
        advanceUntilIdle()

        val run = vm.uiState.value.activeRun
        assertNotNull(run)
        assertEquals(AppScreen.AdventureMap, vm.uiState.value.screen)

        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val powerNode = adv.mapNodes.first { it.id == "d_power_1" }
        assertTrue(vm.isNodeAvailable(run!!, powerNode))

        // Select Power Shrine
        vm.selectMapNode("d_power_1")
        assertEquals(AppScreen.PowerDraft, vm.uiState.value.screen)
        assertEquals(3, vm.uiState.value.powerDraftOptions.size)

        val chosenPower = vm.uiState.value.powerDraftOptions.first()
        vm.pickPowerReward(chosenPower)
        advanceUntilIdle()

        val updatedRun = vm.uiState.value.activeRun!!
        assertTrue(updatedRun.activePowerIds.contains(chosenPower.id))
        assertTrue(updatedRun.completedNodeIds.contains("d_power_1"))
        assertEquals(AppScreen.AdventureMap, vm.uiState.value.screen)
        // Branching nodes d_fight_1a and d_fight_1b both become available
        assertTrue(vm.isNodeAvailable(updatedRun, adv.mapNodes.first { it.id == "d_fight_1a" }))
        assertTrue(vm.isNodeAvailable(updatedRun, adv.mapNodes.first { it.id == "d_fight_1b" }))
    }

    @Test
    fun `playing unit passes priority to enemy and Burst spell keeps priority on player`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }
        val unitCard = HandCardInstance(
            instanceId = "hc_unit",
            template = CardCatalog.getCard("card_cithria"), // 1-cost unit
            effectiveCost = 1
        )
        val burstCard = HandCardInstance(
            instanceId = "hc_burst",
            template = CardCatalog.getCard("card_prismatic_barrier"), // 2-cost Burst
            effectiveCost = 2
        )
        val enemyUnit = CardCatalog.getCard("card_cithria")
        val state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_garen",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 15,
            enemyMaxHp = 15,
            playerMana = 3,
            enemyMana = 2,
            playerHand = listOf(burstCard, unitCard),
            enemyHand = listOf(enemyUnit),
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.PLAYER
        )

        // Burst spell resolves immediately and keeps priority on PLAYER
        val afterBurst = CombatEngine.playCardFromHand(state, "hc_burst")
        assertEquals(PriorityHolder.PLAYER, afterBurst.priorityHolder)
        assertEquals(CombatPhase.MAIN_ACTION_PHASE, afterBurst.phase)

        // Playing a unit summons it and switches priority to ENEMY
        val afterUnit = CombatEngine.playCardFromHand(afterBurst, "hc_unit")
        assertEquals(1, afterUnit.playerBoard.size)
        assertEquals(PriorityHolder.ENEMY, afterUnit.priorityHolder)

        // EnemyAIController plays its unit and returns priority to PLAYER
        val afterAi = EnemyAIController.executeTurn(afterUnit)
        assertEquals(1, afterAi.enemyBoard.size)
        assertEquals(PriorityHolder.PLAYER, afterAi.priorityHolder)
    }

    @Test
    fun `fast spell enters SPELL_STACK_PHASE and resolves LIFO when opponent passes`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }
        val fastShot = HandCardInstance(
            instanceId = "hc_fast",
            template = CardCatalog.getCard("card_mystic_shot"), // 2-cost Fast, deal 2
            effectiveCost = 2
        )
        val state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_jinx",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 15,
            enemyMaxHp = 15,
            playerMana = 2,
            enemyMana = 1,
            playerHand = listOf(fastShot),
            enemyHand = emptyList(),
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.PLAYER
        )

        val onStack = CombatEngine.playCardFromHand(state, "hc_fast")
        assertEquals(CombatPhase.SPELL_STACK_PHASE, onStack.phase)
        assertEquals(PriorityHolder.ENEMY, onStack.priorityHolder)
        assertEquals(1, onStack.spellStack.size)
        assertEquals(PriorityHolder.PLAYER, onStack.lastStackCaster)

        // AI has no reactive Fast spell -> AI passes to resolve Spell Stack LIFO
        val resolved = EnemyAIController.executeTurn(onStack)
        assertTrue(resolved.spellStack.isEmpty())
        assertEquals(CombatPhase.MAIN_ACTION_PHASE, resolved.phase)
        // Priority returns to opponent of lastStackCaster (PLAYER -> ENEMY)
        assertEquals(PriorityHolder.ENEMY, resolved.priorityHolder)
        // Jinx 1★ dealt 1 on play + Mystic Shot dealt 2 = 3 damage total (15 -> 12)
        assertEquals(12, resolved.enemyNexusHp)
    }

    @Test
    fun `consecutive passes advance round bank spell mana draw cards and swap attack token`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }
        val drawCard = HandCardInstance(
            instanceId = "hc_draw",
            template = CardCatalog.getCard("card_cithria"),
            effectiveCost = 1
        )
        val state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_garen",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            round = 1,
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 15,
            enemyMaxHp = 15,
            playerMana = 4, // up to 3 unspent Unit Mana banks into Spell Mana
            playerMaxMana = 4,
            playerSpellMana = 0,
            enemyMana = 1,
            enemyMaxMana = 1,
            enemySpellMana = 0,
            playerHasAttackToken = true,
            enemyHasAttackToken = false,
            playerDrawPile = listOf(drawCard),
            enemyDrawPool = listOf(CardCatalog.getCard("card_cithria")),
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.PLAYER,
            consecutivePasses = 0
        )

        val afterPlayerPass = CombatEngine.passPriority(state)
        assertEquals(1, afterPlayerPass.consecutivePasses)
        assertEquals(PriorityHolder.ENEMY, afterPlayerPass.priorityHolder)

        // Enemy has no cards in hand -> AI passes (consecutivePasses == 2 -> Round 2)
        val nextRound = EnemyAIController.executeTurn(afterPlayerPass)
        assertEquals(2, nextRound.round)
        assertEquals(5, nextRound.playerMana)
        assertEquals(5, nextRound.playerMaxMana)
        assertEquals(3, nextRound.playerSpellMana)
        assertEquals(1, nextRound.enemySpellMana)
        assertFalse(nextRound.playerHasAttackToken)
        assertTrue(nextRound.enemyHasAttackToken)
        assertEquals(PriorityHolder.ENEMY, nextRound.priorityHolder)
        assertEquals(1, nextRound.playerHand.size)
        assertEquals(1, nextRound.enemyHand.size)
    }

    @Test
    fun `viewModel automatically triggers EnemyAIController after 700ms delay when priority shifts to enemy`() = runTest(testDispatcher) {
        val repo = GameRepository(FakeGameDao(), testDispatcher)
        repo.ensureSeeded()
        val vm = GameViewModel(repo, aiStepDelayMs = 700L)
        advanceUntilIdle()

        vm.startAdventure("adv_demacia_outskirts")
        advanceUntilIdle()
        vm.selectMapNode("d_power_1")
        vm.pickPowerReward(vm.uiState.value.powerDraftOptions.first())
        advanceUntilIdle()

        vm.selectMapNode("d_fight_1a")
        runCurrent()

        val startCombat = vm.uiState.value.combatState
        assertNotNull(startCombat)
        assertEquals(PriorityHolder.PLAYER, startCombat!!.priorityHolder)

        // Pass priority -> ENEMY gets priority; AI should NOT execute before 700ms
        vm.passTurn()
        runCurrent()
        val afterPass = vm.uiState.value.combatState!!
        assertEquals(PriorityHolder.ENEMY, afterPass.priorityHolder)

        advanceTimeBy(699L)
        runCurrent()
        assertEquals(afterPass, vm.uiState.value.combatState)

        // At 700ms, EnemyAIController executes automatically (summons 1-cost unit -> PLAYER, or passes -> Round 2)
        advanceTimeBy(2L)
        runCurrent()
        val afterAi = vm.uiState.value.combatState!!
        assertTrue(afterAi != afterPass)
        assertTrue(afterAi.priorityHolder == PriorityHolder.PLAYER || afterAi.round == 2)

        // Once AI finishes any Round 2 opening action, priority returns to PLAYER
        advanceUntilIdle()
        assertEquals(PriorityHolder.PLAYER, vm.uiState.value.combatState!!.priorityHolder)
    }

    @Test
    fun `fast spell during attack declaration resolves stack via AI and returns priority to PLAYER`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }
        val ally = UnitOnBoard(
            instanceId = "p1",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = true,
            power = 2,
            health = 2,
            maxHealth = 2,
            keywords = emptySet()
        )
        val fastShot = HandCardInstance(
            instanceId = "hc_fast",
            template = CardCatalog.getCard("card_mystic_shot"),
            effectiveCost = 2
        )
        val state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_garen",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 15,
            enemyMaxHp = 15,
            playerMana = 2,
            enemyMana = 1,
            playerHasAttackToken = true,
            playerBoard = listOf(ally),
            playerHand = listOf(fastShot),
            enemyHand = emptyList(),
            phase = CombatPhase.COMBAT_DECLARE_ATTACK_PHASE,
            attackingUnitIds = listOf("p1"),
            priorityHolder = PriorityHolder.PLAYER
        )

        val onStack = CombatEngine.playCardFromHand(state, "hc_fast")
        assertEquals(CombatPhase.COMBAT_DECLARE_ATTACK_PHASE, onStack.phase)
        assertEquals(PriorityHolder.ENEMY, onStack.priorityHolder)
        assertEquals(1, onStack.spellStack.size)

        val resolved = EnemyAIController.executeTurn(onStack)
        assertTrue(resolved.spellStack.isEmpty())
        assertEquals(CombatPhase.COMBAT_DECLARE_ATTACK_PHASE, resolved.phase)
        assertEquals(PriorityHolder.PLAYER, resolved.priorityHolder)
        assertEquals(13, resolved.enemyNexusHp)
    }

    @Test
    fun `fast spell while defending resolves stack and keeps PLAYER in COMBAT_DECLARE_BLOCK_PHASE`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }
        val enemyAtk = UnitOnBoard(
            instanceId = "e1",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 2,
            health = 2,
            maxHealth = 2,
            keywords = emptySet()
        )
        val fastShot = HandCardInstance(
            instanceId = "hc_fast",
            template = CardCatalog.getCard("card_mystic_shot"),
            effectiveCost = 2
        )
        val state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_garen",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 15,
            enemyMaxHp = 15,
            playerMana = 2,
            enemyMana = 1,
            playerHasAttackToken = false,
            enemyHasAttackToken = false,
            playerInitiatedCombat = false,
            enemyBoard = listOf(enemyAtk),
            attackingUnitIds = listOf("e1"),
            playerHand = listOf(fastShot),
            enemyHand = emptyList(),
            phase = CombatPhase.COMBAT_DECLARE_BLOCK_PHASE,
            priorityHolder = PriorityHolder.PLAYER
        )

        val onStack = CombatEngine.playCardFromHand(state, "hc_fast")
        assertEquals(PriorityHolder.ENEMY, onStack.priorityHolder)

        val resolved = EnemyAIController.executeTurn(onStack)
        assertTrue(resolved.spellStack.isEmpty())
        assertEquals(CombatPhase.COMBAT_DECLARE_BLOCK_PHASE, resolved.phase)
        assertEquals(PriorityHolder.PLAYER, resolved.priorityHolder)
        assertTrue(resolved.enemyBoard.isEmpty())
        assertEquals(30, resolved.playerNexusHp)
    }

    @Test
    fun `enemy node powers Stone Ward For Demacia Enlightened Harmony Living Shadow and Glorious Evolution work`() {
        // 1. Stone Ward adds +5 Max HP
        val demacia = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val stoneWardNode = demacia.mapNodes.first { it.id == "d_fight_1b" }
        val baseRun = RunState(
            runId = "run_1",
            adventureId = demacia.id,
            championId = "champ_garen",
            currentNodeId = "d_fight_1b",
            completedNodeIds = emptyList(),
            currentNexusHp = 30,
            maxNexusHp = 30,
            gold = 100,
            rerollsRemaining = 2,
            revivesRemaining = 1,
            activePowerIds = emptyList(),
            runDeck = listOf(DeckCardEntry("card_cithria", 4))
        )
        val loadout = ChampionLoadout("champ_garen", starLevel = 1)
        val stoneEncounter = CombatEngine.createEncounter(baseRun, loadout, demacia, stoneWardNode)
        assertEquals(stoneWardNode.enemyMaxHp + 5, stoneEncounter.enemyMaxHp)
        assertEquals(stoneWardNode.enemyMaxHp + 5, stoneEncounter.enemyNexusHp)

        // 2. For Demacia! buffs enemy board +1|+1 on even rounds
        val bossNode = demacia.mapNodes.first { it.id == "d_boss" }
        val garenEnemy = UnitOnBoard(
            instanceId = "eg_1",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 2,
            health = 2,
            maxHealth = 2,
            keywords = emptySet()
        )
        val round1BossState = CombatState(
            encounterNode = bossNode,
            adventure = demacia,
            championId = "champ_garen",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            round = 1,
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 28,
            enemyMaxHp = 28,
            enemyBoard = listOf(garenEnemy),
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.PLAYER,
            consecutivePasses = 1
        )
        val round2BossState = CombatEngine.passPriority(round1BossState)
        assertEquals(2, round2BossState.round)
        assertEquals(3, round2BossState.enemyBoard.first().power)
        assertEquals(3, round2BossState.enemyBoard.first().health)

        // 3. Enlightened Harmony heals Karma Nexus +1 when enemy casts spell
        val ionia = AdventureCatalog.getAdventure("adv_ionia_woods")
        val karmaBoss = ionia.mapNodes.first { it.id == "i_boss" }
        val karmaState = CombatState(
            encounterNode = karmaBoss,
            adventure = ionia,
            championId = "champ_lux",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 30,
            enemyMaxHp = 35,
            enemyMana = 4,
            playerBoard = listOf(
                UnitOnBoard("p_1", CardCatalog.getCard("card_cithria"), true, 2, 2, 2, emptySet())
            ),
            enemyHand = listOf(CardCatalog.getCard("card_mystic_shot")),
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.ENEMY
        )
        val afterKarmaCast = EnemyAIController.executeTurn(karmaState)
        assertEquals(31, afterKarmaCast.enemyNexusHp)

        // 4. Glorious Evolution grants +1|+1 and random keyword on enemy summon
        val zaun = AdventureCatalog.getAdventure("adv_zaun_foundry")
        val viktorBoss = zaun.mapNodes.first { it.id == "z_boss" }
        val viktorState = CombatState(
            encounterNode = viktorBoss,
            adventure = zaun,
            championId = "champ_jinx",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 45,
            enemyMaxHp = 45,
            enemyMana = 3,
            enemyHand = listOf(CardCatalog.getCard("card_cithria")),
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.ENEMY
        )
        val afterViktorSummon = EnemyAIController.executeTurn(viktorState)
        val summoned = afterViktorSummon.enemyBoard.first()
        // Base Cithria is 2|2, +1|+1 from 3.0★ adventure, +1|+1 from Glorious Evolution -> 4|4 + extra keyword
        assertEquals(4, summoned.power)
        assertEquals(4, summoned.health)
        assertTrue(summoned.keywords.size >= 2)
    }

    @Test
    fun `wild inspiration discounts created cards concussive palm summons tail and jinx level up creates rocket`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        // Wild Inspiration discounts created card by 1
        val createdSpell = HandCardInstance(
            instanceId = "hc_created",
            template = CardCatalog.getCard("card_concussive_palm"), // cost 4
            effectiveCost = 4,
            isCreated = true
        )
        val jinxBoard = UnitOnBoard(
            instanceId = "u_jinx",
            template = CardCatalog.getCard("card_jinx"),
            ownerIsPlayer = true,
            power = 4,
            health = 3,
            maxHealth = 3,
            keywords = setOf(Keyword.QUICK_ATTACK)
        )
        val enemyUnit = UnitOnBoard(
            instanceId = "e_1",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 2,
            health = 2,
            maxHealth = 2,
            keywords = emptySet()
        )
        val state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_jinx",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = listOf(CardCatalog.getPower("pow_wild_inspiration")),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 15,
            enemyMaxHp = 15,
            playerMana = 3,
            enemyMana = 1,
            playerHand = listOf(createdSpell),
            playerBoard = listOf(jinxBoard),
            enemyBoard = listOf(enemyUnit),
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.PLAYER
        )

        assertEquals(3, state.effectivePlayCost(createdSpell))
        assertTrue(state.canPlayCard(createdSpell))

        // Playing Concussive Palm empties hand -> Jinx levels up (+4 Nexus dmg & creates Fleeting Super Mega Death Rocket!)
        val onStack = CombatEngine.playCardFromHand(state, "hc_created")
        val resolved = EnemyAIController.executeTurn(onStack)

        assertTrue(resolved.enemyBoard.first().isStunned)
        assertTrue(resolved.playerBoard.any { it.template.id == "card_tail_of_the_dragon" })
        assertTrue(resolved.playerBoard.first { it.template.id == "card_jinx" }.isLeveledUp)
        assertTrue(resolved.playerHand.any { it.template.id == "card_super_mega_rocket" && it.isCreated })
        // Enemy Nexus: 15 - 1 (Jinx 1★ on play) - 4 (Jinx Level Up) = 10
        assertEquals(10, resolved.enemyNexusHp)
    }

    @Test
    fun `slain units and resolved spells move to graveyard while survivors return to bench`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        val strongAlly = UnitOnBoard(
            instanceId = "p_strong",
            template = CardCatalog.getCard("card_garen"), // 5|5
            ownerIsPlayer = true,
            power = 5,
            health = 5,
            maxHealth = 5,
            keywords = setOf(Keyword.REGENERATION)
        )
        val fragileEnemy = UnitOnBoard(
            instanceId = "e_fragile",
            template = CardCatalog.getCard("card_cithria"), // 2|2
            ownerIsPlayer = false,
            power = 2,
            health = 2,
            maxHealth = 2,
            keywords = emptySet()
        )
        val burstSpell = HandCardInstance(
            instanceId = "hc_burst",
            template = CardCatalog.getCard("card_prismatic_barrier"),
            effectiveCost = 2
        )

        var state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_garen",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 15,
            enemyMaxHp = 15,
            playerMana = 4,
            enemyMana = 1,
            playerHasAttackToken = true,
            playerHand = listOf(burstSpell),
            playerBoard = listOf(strongAlly),
            enemyBoard = listOf(fragileEnemy),
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.PLAYER
        )

        // 1. Cast Burst spell -> effect activates -> spell goes to playerGraveyard
        state = CombatEngine.playCardFromHand(state, "hc_burst")
        assertTrue(state.playerGraveyard.any { it.id == "card_prismatic_barrier" })

        // 2. Move strongAlly from bench into Shared Battlefield attack & resolve block
        state = CombatEngine.enterAttackDeclaration(state)
        state = CombatEngine.toggleUnitAttack(state, "p_strong")
        assertEquals(listOf("p_strong"), state.attackingUnitIds)

        state = CombatEngine.commitPlayerAttack(state)
        state = state.copy(
            priorityHolder = PriorityHolder.ENEMY,
            blockPairings = mapOf("p_strong" to "e_fragile")
        )
        state = CombatEngine.resolveCombatResolution(state, playerIsAttacking = true, logs = state.combatLog.toMutableList())

        // Slain enemy enters enemyGraveyard; surviving ally returns to bench (attackingUnitIds cleared)
        assertTrue(state.enemyBoard.isEmpty())
        assertTrue(state.enemyGraveyard.any { it.id == "card_cithria" })
        assertEquals(1, state.playerBoard.count { it.instanceId == "p_strong" })
    }

    @Test
    fun `anivia lv30 baseline stats starter deck and unlimited test resources match spec`() = runTest {
        val anivia = CardCatalog.getChampion("champ_anivia")
        assertEquals(9, anivia.baseDeck.size)
        assertEquals(18, anivia.baseDeck.sumOf { it.copies })
        assertEquals(listOf(2, 3, 4, 5, 6), anivia.starPowers.map { it.starLevel })

        val lv30Baseline = ChampionLoadout(
            championId = "champ_anivia",
            isUnlocked = true,
            starLevel = 2,
            championLevel = 30
        )
        assertEquals(40, lv30Baseline.maxNexusHp)
        assertEquals(4, lv30Baseline.victoryHeal)
        assertEquals(300, lv30Baseline.startingGold)
        assertEquals(4, lv30Baseline.startingRerolls)
        assertEquals(1, lv30Baseline.startingManaBonus)
        assertEquals(0.445, lv30Baseline.rarityOdds.common, 0.0001)
        assertEquals(0.400, lv30Baseline.rarityOdds.rare, 0.0001)
        assertEquals(0.125, lv30Baseline.rarityOdds.epic, 0.0001)
        assertEquals(0.030, lv30Baseline.rarityOdds.legendary, 0.0001)

        val repo = GameRepository(FakeGameDao(), testDispatcher)
        repo.ensureSeeded()
        val vm = GameViewModel(repo)
        advanceUntilIdle()

        assertEquals(999_999, vm.uiState.value.legendProfile.wildFragments)
        assertEquals(999_999, vm.uiState.value.legendProfile.starCrystals)
        assertEquals(999_999, vm.uiState.value.legendProfile.novaCrystals)
        assertEquals(999_999, vm.uiState.value.legendProfile.gemstones)
        assertTrue(vm.uiState.value.legendProfile.ownedRelicIds.containsAll(CardCatalog.relics.map { it.id }))

        val seededAnivia = vm.uiState.value.championLoadouts["champ_anivia"]!!
        assertTrue(seededAnivia.isUnlocked)
        assertEquals(30, seededAnivia.championLevel)

        // Upgrade Anivia star power sequentially skipping omitted 1★ (2 -> 3)
        vm.upgradeStarPower("champ_anivia", 3)
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.championLoadouts["champ_anivia"]!!.starLevel)

        // Test Mode max helper jumps to 6★ Lv.30 + all constellation nodes
        vm.maxChampionForTesting("champ_anivia")
        advanceUntilIdle()
        val maxed = vm.uiState.value.championLoadouts["champ_anivia"]!!
        assertEquals(6, maxed.starLevel)
        assertEquals(30, maxed.championLevel)
        assertEquals(anivia.constellationNodes.size, maxed.unlockedConstellationNodes.size)
    }

    @Test
    fun `anivia elemental mana ramp ho nhan summon damage wild mystics arrow and clash of giants discount work`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        val caprineCard = HandCardInstance(
            instanceId = "hc_cap",
            template = CardCatalog.getCard("card_flame_eyed_caprine"), // 3|2 Tough
            effectiveCost = 4
        )
        val mysticsCard = HandCardInstance(
            instanceId = "hc_mys",
            template = CardCatalog.getCard("card_wild_mystics"), // 2|2 Overwhelm
            effectiveCost = 2
        )
        val harshWinds = HandCardInstance(
            instanceId = "hc_hw",
            template = CardCatalog.getCard("card_harsh_winds"), // 5-cost Burst Elemental + draw 1
            effectiveCost = 5
        )
        val clash = HandCardInstance(
            instanceId = "hc_clash",
            template = CardCatalog.getCard("card_clash_of_giants"), // 13-cost Slow Elemental
            effectiveCost = 13
        )
        val enemyA = UnitOnBoard("e1", CardCatalog.getCard("card_cithria"), false, 5, 4, 4, emptySet())
        val enemyB = UnitOnBoard("e2", CardCatalog.getCard("card_laurent_protege"), false, 3, 4, 4, emptySet())

        var state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_anivia",
            starLevel = 3,
            equippedRelics = listOf(CardCatalog.getRelic("R0017")),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 40,
            playerMaxHp = 40,
            enemyNexusHp = 20,
            enemyMaxHp = 20,
            playerMana = 9,
            playerMaxMana = 9,
            playerHand = listOf(mysticsCard, caprineCard, harshWinds, clash),
            playerDrawPile = listOf(HandCardInstance("draw_1", CardCatalog.getCard("card_cithria"), effectiveCost = 1)),
            enemyBoard = listOf(enemyA, enemyB),
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.PLAYER
        )

        // Playing Wild Mystics creates Tên Đóng Băng in hand
        state = CombatEngine.playCardFromHand(state, "hc_mys")
        assertTrue(state.playerHand.any { it.template.id == "card_frozen_arrow" })
        val enemyTurnPassed = state.copy(priorityHolder = PriorityHolder.PLAYER)

        // Playing Hỏa Nhân deals 1 + 1 (Luden) = 2 to Enemy Nexus and all enemy units
        state = CombatEngine.playCardFromHand(enemyTurnPassed, "hc_cap")
        assertEquals(18, state.enemyNexusHp)
        assertEquals(2, state.enemyBoard.first { it.instanceId == "e1" }.health)
        assertEquals(2, state.enemyBoard.first { it.instanceId == "e2" }.health)

        // Playing Harsh Winds at 9 Max Mana:
        // - Frostbites 2 enemies + draws 1 card
        // - Winter's Boon II grants +1 empty Mana gem (+1 temporary Mana for next round)
        // - Clash of Giants drops cost 13 -> 12
        state = state.copy(playerMana = 5, priorityHolder = PriorityHolder.PLAYER)
        state = CombatEngine.playCardFromHand(state, "hc_hw")
        assertEquals(9, state.playerMaxMana)
        assertEquals(1, state.pendingEmptyManaGems)
        assertFalse(state.isEnlightened) // Enlightened is checked strictly at Round Start when regularMana >= 10
        assertTrue(state.enemyBoard.all { it.isFrostbitten })
        assertTrue(state.playerHand.any { it.instanceId == "draw_1" })
        val clashInHand = state.playerHand.first { it.instanceId == "hc_clash" }
        assertEquals(12, state.effectivePlayCost(clashInHand))

        val nextRound = CombatEngine.advanceToNextRound(state, mutableListOf())
        assertEquals(10, nextRound.playerMaxMana)
        assertEquals(10, nextRound.playerMana)
        assertTrue(nextRound.isEnlightened)
    }

    @Test
    fun `crystal stormbird guardian follower mortal prophet endurance and eggnivia revival work`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        val guardian = UnitOnBoard("u_guard", CardCatalog.getCard("card_guardian_follower"), true, 4, 5, 5, setOf(Keyword.CHALLENGER))
        val prophet = UnitOnBoard("u_proph", CardCatalog.getCard("card_mortal_prophet"), true, 0, 5, 5, emptySet())
        val anivia = UnitOnBoard("u_anivia", CardCatalog.getCard("card_anivia"), true, 3, 5, 5, setOf(Keyword.ELEMENTAL))
        val stormbird = HandCardInstance("hc_bird", CardCatalog.getCard("card_crystal_stormbird"), effectiveCost = 5)
        val frostbittenEnemy = UnitOnBoard(
            instanceId = "e_zero",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 2,
            health = 4,
            maxHealth = 4,
            keywords = emptySet(),
            isFrostbitten = true // 0 Power -> takes double damage from Anivia 6★ Crystallize!
        )

        var state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_anivia",
            starLevel = 6, // Includes 4★ Endurance & 6★ Crystallize
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            round = 10,
            playerNexusHp = 35,
            playerMaxHp = 40,
            enemyNexusHp = 20,
            enemyMaxHp = 20,
            playerMana = 10,
            playerMaxMana = 10,
            isEnlightened = true,
            playerHasAttackToken = true,
            playerHand = listOf(stormbird),
            playerBoard = listOf(guardian, prophet, anivia),
            enemyBoard = listOf(frostbittenEnemy),
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.PLAYER
        )

        // Play Chim Bão (4/5):
        // - Elemental skill increments elemental count -> 3★ + 2★ (Enlightened) grants all allies +1|+1:
        //   * Guardian Follower (4/5 -> 5/6) takes 0 damage from allied skill (stays 6 HP)
        //   * Mortal Prophet (0/5 -> 1/6) takes 2 -> 1/4, Endurance +1|+1 -> 2|5, deals 1 to Enemy Nexus (20 -> 19)
        //   * Anivia Lv1 (3/5 -> 4/6) takes 2 -> 4/4, Endurance +1|+1 -> 5/5
        //   * Frostbitten Enemy (0 Power) takes 2 * 2 = 4 damage via 6★ Crystallize -> slain!
        state = CombatEngine.playCardFromHand(state, "hc_bird")
        assertEquals(6, state.playerBoard.first { it.instanceId == "u_guard" }.health)
        val prophAfter = state.playerBoard.first { it.instanceId == "u_proph" }
        assertEquals(2, prophAfter.power)
        assertEquals(5, prophAfter.health)
        assertEquals(19, state.enemyNexusHp)
        assertTrue(state.enemyBoard.isEmpty())

        // Level up Anivia via Round Start while Enlightened -> +1|+1 (5/5 -> 6/6)
        state = state.copy(
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.PLAYER,
            consecutivePasses = 1
        )
        state = CombatEngine.passPriority(state)
        val leveledAnivia = state.playerBoard.first { it.instanceId == "u_anivia" }
        assertTrue(leveledAnivia.isLeveledUp)
        assertEquals(6, leveledAnivia.power)
        assertEquals(6, leveledAnivia.health)

        // Anivia Lv2 dies -> Eggnivia (diedAtLevel = 2) -> Round Start hatches back into Anivia Lv2 (4/6)!
        val enemyStrong = UnitOnBoard("e_big", CardCatalog.getCard("card_garen"), false, 10, 10, 10, emptySet())
        state = state.copy(
            priorityHolder = PriorityHolder.PLAYER,
            phase = CombatPhase.COMBAT_DECLARE_ATTACK_PHASE,
            enemyBoard = listOf(enemyStrong),
            attackingUnitIds = listOf("u_anivia"),
            blockPairings = mapOf("u_anivia" to "e_big")
        )
        state = CombatEngine.resolveCombatResolution(state, playerIsAttacking = true, logs = state.combatLog.toMutableList())
        val egg = state.playerBoard.find { it.instanceId == "u_anivia" }
        assertNotNull(egg)
        assertEquals("card_eggnivia", egg!!.template.id)
        assertEquals(2, egg.health)
        assertEquals(2, egg.diedAtLevel)

        // Advance round -> Round Start at 10 regularMana hatches Eggnivia into Lv2 Anivia (4/6)
        state = state.copy(
            phase = CombatPhase.MAIN_ACTION_PHASE,
            priorityHolder = PriorityHolder.PLAYER,
            consecutivePasses = 1
        )
        val nextRound = CombatEngine.passPriority(state)
        val hatched = nextRound.playerBoard.find { it.instanceId == "u_anivia" }
        assertNotNull(hatched)
        assertEquals("card_anivia", hatched!!.template.id)
        assertTrue(hatched.isLeveledUp)
        assertEquals(4, hatched.power)
        assertEquals(6, hatched.health)
    }

    @Test
    fun `mana safeguards clamp bounds trigger perfected manaflow on round 1 and refill mana on item play`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }
        val anivia = CardCatalog.getChampion("champ_anivia")
        val runWithManaflow = RunState(
            runId = "run_mana_test",
            adventureId = adv.id,
            championId = "champ_anivia",
            currentNodeId = node.id,
            completedNodeIds = emptyList(),
            currentNexusHp = 40,
            maxNexusHp = 40,
            gold = 300,
            rerollsRemaining = 4,
            revivesRemaining = 1,
            activePowerIds = listOf("pow_manaflow"),
            runDeck = anivia.baseDeck
        )
        // High starting mana sources (5★ + Lv30 + relics) are clamped to max 10
        val maxedLoadout = ChampionLoadout(
            championId = "champ_anivia",
            isUnlocked = true,
            starLevel = 6,
            championLevel = 30,
            equippedRelics = listOf("R0082", "R0082", "R0082")
        )
        val clampedEncounter = CombatEngine.createEncounter(runWithManaflow, maxedLoadout, adv, node)
        assertTrue(clampedEncounter.playerMaxMana in 1..10)
        assertTrue(clampedEncounter.playerMana in 0..clampedEncounter.playerMaxMana)

        // Round 1 with Perfected Manaflow grants +2 Mana gems immediately (base 2 -> 4)
        val baseLoadout = ChampionLoadout(
            championId = "champ_anivia",
            isUnlocked = true,
            starLevel = 2,
            championLevel = 30
        )
        val round1Manaflow = CombatEngine.createEncounter(runWithManaflow, baseLoadout, adv, node)
        assertEquals(4, round1Manaflow.playerMaxMana)
        assertEquals(4, round1Manaflow.playerMana)

        // Item with refillManaOnPlay refills playerMana up to playerMaxMana
        val refillItem = ItemTemplate(
            id = "test_mana_refill",
            name = "Mana Crystal",
            rarity = Rarity.RARE,
            category = ItemCategory.ECONOMY,
            description = "Play: Refill 2 Mana",
            refillManaOnPlay = 2
        )
        val unitWithRefill = HandCardInstance(
            instanceId = "hc_refill",
            template = CardCatalog.getCard("card_wild_mystics"), // cost 2
            attachedItems = listOf(refillItem),
            effectiveCost = 2
        )
        val manaState = round1Manaflow.copy(
            playerMana = 3,
            playerMaxMana = 3,
            playerHand = listOf(unitWithRefill)
        )
        val afterPlay = CombatEngine.playCardFromHand(manaState, "hc_refill")
        assertEquals(3, afterPlay.playerMana)
        assertTrue(afterPlay.playerMana <= afterPlay.playerMaxMana)
    }

    @Test
    fun `six star champion starts at max 3 mana without mana power and pow_manaflow grants +2 then ramps +1 per round`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }
        val anivia = CardCatalog.getChampion("champ_anivia")

        val baseRun = RunState(
            runId = "run_6star_cap",
            adventureId = adv.id,
            championId = "champ_anivia",
            currentNodeId = node.id,
            completedNodeIds = emptyList(),
            currentNexusHp = 40,
            maxNexusHp = 40,
            gold = 300,
            rerollsRemaining = 4,
            revivesRemaining = 1,
            activePowerIds = emptyList(),
            runDeck = anivia.baseDeck
        )
        val sixStarNoRelic = ChampionLoadout(
            championId = "champ_anivia",
            isUnlocked = true,
            starLevel = 6,
            championLevel = 30,
            equippedRelics = listOf(null, null, null)
        )
        val sixStarWithStarforged = sixStarNoRelic.copy(
            equippedRelics = listOf("R0017", "R0082", "R0013")
        )
        val sixStarTripleStarforged = sixStarNoRelic.copy(
            equippedRelics = listOf("R0082", "R0082", "R0082")
        )

        // EVERY 6★ champion with NO mana power must start Round 1 with exactly 3 mana even with Starforged Gauntlets
        CardCatalog.champions.forEach { champ ->
            val champRun = baseRun.copy(championId = champ.id, runDeck = champ.baseDeck)
            val noRelic = sixStarNoRelic.copy(championId = champ.id)
            val withStarforged = sixStarWithStarforged.copy(championId = champ.id)
            val tripleStarforged = sixStarTripleStarforged.copy(championId = champ.id)
            listOf(noRelic, withStarforged, tripleStarforged).forEach { loadout ->
                val encounter = CombatEngine.createEncounter(champRun, loadout, adv, node)
                assertEquals("${champ.id} 6★ should start at 3 max mana", 3, encounter.playerMaxMana)
                assertEquals("${champ.id} 6★ should start at 3 mana", 3, encounter.playerMana)
            }
        }

        // With pow_manaflow (+2 mana gems at Game Start), 6★ starts at 5 mana and increases strictly by +1 per round
        val powerRun = baseRun.copy(activePowerIds = listOf("pow_manaflow"))
        var state = CombatEngine.createEncounter(powerRun, sixStarWithStarforged, adv, node)
        assertEquals(5, state.playerMaxMana)
        assertEquals(5, state.playerMana)

        val expectedByRound = listOf(6, 7, 8, 9, 10, 10, 10)
        expectedByRound.forEach { expectedMax ->
            state = CombatEngine.advanceToNextRound(state, mutableListOf())
            assertEquals(expectedMax, state.playerMaxMana)
            assertEquals(expectedMax, state.playerMana)
        }
    }

    @Test
    fun `champion roster contains anivia tryndamere and tahm kench stale db loadouts are cleaned and deck cards have unique art`() = runTest {
        assertEquals(listOf("champ_anivia", "champ_tryndamere", "champ_tahm_kench"), CardCatalog.champions.map { it.id })

        val dao = FakeGameDao()
        val repo = GameRepository(dao, testDispatcher)
        // Simulate stale database rows from earlier multi-champion builds
        dao.upsertChampionLoadout(ChampionLoadoutEntity.fromDomain(ChampionLoadout(championId = "champ_jinx", isUnlocked = true)))
        dao.upsertChampionLoadout(ChampionLoadoutEntity.fromDomain(ChampionLoadout(championId = "champ_yasuo", isUnlocked = true)))
        repo.saveActiveRun(
            RunState(
                runId = "stale_run",
                adventureId = "adv_demacia_outskirts",
                championId = "champ_jinx",
                currentNodeId = "d_fight_1a",
                completedNodeIds = emptyList(),
                currentNexusHp = 30,
                maxNexusHp = 30,
                gold = 100,
                rerollsRemaining = 2,
                revivesRemaining = 1,
                activePowerIds = emptyList(),
                runDeck = emptyList()
            )
        )

        repo.ensureSeeded()
        val vm = GameViewModel(repo)
        advanceUntilIdle()

        assertEquals(setOf("champ_anivia", "champ_tryndamere", "champ_tahm_kench"), vm.uiState.value.championLoadouts.keys)
        assertNotNull(dao.getChampionLoadout("champ_jinx"))
        assertNotNull(dao.getChampionLoadout("champ_yasuo"))
        assertEquals("champ_anivia", vm.uiState.value.selectedChampionId)
        assertNull(dao.getSavedRun())

        // All 9 cards in Anivia's starter deck + Eggnivia token have distinct non-null illustrations
        val aniviaCardIds = CardCatalog.getChampion("champ_anivia").baseDeck.map { it.cardId } + "card_eggnivia"
        val artResources = aniviaCardIds.map { cardId ->
            val res = cardPortraitRes(cardId)
            assertNotNull("Expected illustration for $cardId", res)
            res!!
        }
        assertEquals(10, artResources.size)
        assertEquals(10, artResources.toSet().size)

        // All 9 cards in Tryndamere's starter deck have distinct non-null full-frame illustrations
        val tryndamereCardIds = CardCatalog.getChampion("champ_tryndamere").baseDeck.map { it.cardId }
        val tryndArtResources = tryndamereCardIds.map { cardId ->
            val res = cardPortraitRes(cardId)
            assertNotNull("Expected full-frame illustration for $cardId", res)
            res!!
        }
        assertEquals(9, tryndArtResources.size)
        assertEquals(9, tryndArtResources.toSet().size)

        // All 9 cards in Tahm Kench's starter deck + Acquired Taste token have distinct non-null illustrations
        val tahmCardIds = CardCatalog.getChampion("champ_tahm_kench").baseDeck.map { it.cardId } + "card_acquired_taste"
        val tahmArtResources = tahmCardIds.map { cardId ->
            val res = cardPortraitRes(cardId)
            assertNotNull("Expected illustration for $cardId", res)
            res!!
        }
        assertEquals(10, tahmArtResources.size)
        assertEquals(10, tahmArtResources.toSet().size)
    }

    @Test
    fun `zero damage and frostbitten attackers do not break barrier or spellshield`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        val frostbittenAtk = UnitOnBoard(
            instanceId = "atk_frost",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = true,
            power = 5,
            health = 4,
            maxHealth = 4,
            keywords = setOf(Keyword.IMPACT),
            impactStacks = 1,
            isFrostbitten = true
        )
        val barrierBlocker = UnitOnBoard(
            instanceId = "blk_bar",
            template = CardCatalog.getCard("card_brightsteel_protector"),
            ownerIsPlayer = false,
            power = 3,
            health = 2,
            maxHealth = 2,
            keywords = setOf(Keyword.BARRIER),
            hasBarrier = true
        )
        val spellShieldEnemy = UnitOnBoard(
            instanceId = "e_ss",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 2,
            health = 2,
            maxHealth = 2,
            keywords = setOf(Keyword.SPELLSHIELD),
            hasSpellShield = true
        )
        val state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_garen",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 20,
            enemyMaxHp = 20,
            playerBoard = listOf(frostbittenAtk),
            enemyBoard = listOf(barrierBlocker, spellShieldEnemy),
            attackingUnitIds = listOf("atk_frost"),
            blockPairings = mapOf("atk_frost" to "blk_bar"),
            phase = CombatPhase.COMBAT_DECLARE_BLOCK_PHASE
        )

        val afterCombat = CombatEngine.resolveCombatResolution(state, playerIsAttacking = true, logs = mutableListOf())
        // 0-power Frostbitten attacker neither breaks blocker's Barrier nor deals Impact
        assertTrue(afterCombat.enemyBoard.first { it.instanceId == "blk_bar" }.hasBarrier)
        assertEquals(20, afterCombat.enemyNexusHp)

        // Direct 0-damage spell via resolveSingleSpellEffect does not break SpellShield or Barrier
        val zeroDmgSpell = CardCatalog.getCard("card_mystic_shot").copy(effectValue = 0)
        val afterZeroSpell = CombatEngine.resolveSingleSpellEffect(
            afterCombat,
            zeroDmgSpell,
            sourceIsPlayer = true,
            bonusDmg = 0,
            logs = mutableListOf()
        )
        assertTrue(afterZeroSpell.enemyBoard.first { it.instanceId == "blk_bar" }.hasBarrier)
        assertTrue(afterZeroSpell.enemyBoard.first { it.instanceId == "e_ss" }.hasSpellShield)
    }

    @Test
    fun `enemy overwhelm and double attack deal excess damage to player nexus accounting for tough`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        // Enemy 6|5 Double Attack + Overwhelm vs Player 3|2 Tough
        // 1st strike: effectiveHealth = 2 + 1 (Tough) = 3 -> excess = 6 - 3 = 3 to Player Nexus, blocker dies
        // 2nd strike: blocker dead -> Overwhelm deals full 6 to Player Nexus -> total 9 damage (30 -> 21)
        val enemyDoubleOverwhelm = UnitOnBoard(
            instanceId = "e_da_ow",
            template = CardCatalog.getCard("card_ruthless_raider"),
            ownerIsPlayer = false,
            power = 6,
            health = 5,
            maxHealth = 5,
            keywords = setOf(Keyword.DOUBLE_ATTACK, Keyword.OVERWHELM)
        )
        val playerToughBlocker = UnitOnBoard(
            instanceId = "p_tough",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = true,
            power = 2,
            health = 2,
            maxHealth = 2,
            keywords = setOf(Keyword.TOUGH)
        )
        // Standard enemy 5|5 Overwhelm vs Player 3|2 Tough -> effectiveHealth = 3 -> excess = 2 (21 -> 19)
        val enemyStdOverwhelm = UnitOnBoard(
            instanceId = "e_std_ow",
            template = CardCatalog.getCard("card_ruthless_raider"),
            ownerIsPlayer = false,
            power = 5,
            health = 5,
            maxHealth = 5,
            keywords = setOf(Keyword.OVERWHELM)
        )
        val playerToughBlocker2 = UnitOnBoard(
            instanceId = "p_tough_2",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = true,
            power = 1,
            health = 2,
            maxHealth = 2,
            keywords = setOf(Keyword.TOUGH)
        )

        val state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_garen",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 20,
            enemyMaxHp = 20,
            playerBoard = listOf(playerToughBlocker, playerToughBlocker2),
            enemyBoard = listOf(enemyDoubleOverwhelm, enemyStdOverwhelm),
            attackingUnitIds = listOf("e_da_ow", "e_std_ow"),
            blockPairings = mapOf("e_da_ow" to "p_tough", "e_std_ow" to "p_tough_2"),
            phase = CombatPhase.COMBAT_DECLARE_BLOCK_PHASE,
            playerInitiatedCombat = false
        )

        val afterCombat = CombatEngine.resolveCombatResolution(state, playerIsAttacking = false, logs = mutableListOf())
        assertEquals(30 - 9 - 2, afterCombat.playerNexusHp)
        assertTrue(afterCombat.playerBoard.isEmpty())
    }

    @Test
    fun `fury triggers in standard combat resolution for both attacker and blocker`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        val furyAttacker = UnitOnBoard(
            instanceId = "p_fury",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = true,
            power = 4,
            health = 4,
            maxHealth = 4,
            keywords = setOf(Keyword.FURY)
        )
        val weakBlocker = UnitOnBoard(
            instanceId = "e_weak",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 2,
            health = 2,
            maxHealth = 2,
            keywords = emptySet()
        )
        val weakAttacker = UnitOnBoard(
            instanceId = "p_weak",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = true,
            power = 1,
            health = 2,
            maxHealth = 2,
            keywords = emptySet()
        )
        val furyBlocker = UnitOnBoard(
            instanceId = "e_fury",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 3,
            health = 4,
            maxHealth = 4,
            keywords = setOf(Keyword.FURY)
        )

        val state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_lux",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 20,
            enemyMaxHp = 20,
            playerBoard = listOf(furyAttacker, weakAttacker),
            enemyBoard = listOf(weakBlocker, furyBlocker),
            attackingUnitIds = listOf("p_fury", "p_weak"),
            blockPairings = mapOf("p_fury" to "e_weak", "p_weak" to "e_fury"),
            phase = CombatPhase.COMBAT_DECLARE_BLOCK_PHASE
        )

        val afterCombat = CombatEngine.resolveCombatResolution(state, playerIsAttacking = true, logs = mutableListOf())
        val survivingFuryAtk = afterCombat.playerBoard.single { it.instanceId == "p_fury" }
        assertEquals(5, survivingFuryAtk.power) // 4 + 1 from Fury
        assertEquals(3, survivingFuryAtk.health) // 4 - 2 + 1 = 3

        val survivingFuryBlk = afterCombat.enemyBoard.single { it.instanceId == "e_fury" }
        assertEquals(4, survivingFuryBlk.power) // 3 + 1 from Fury
        assertEquals(4, survivingFuryBlk.health) // 4 - 1 + 1 = 4
    }

    @Test
    fun `innate barrier keyword persists after barrier breaks and round end`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        val innateBarrierUnit = UnitOnBoard(
            instanceId = "p_bar",
            template = CardCatalog.getCard("card_brightsteel_protector"),
            ownerIsPlayer = true,
            power = 3,
            health = 2,
            maxHealth = 2,
            keywords = setOf(Keyword.BARRIER, Keyword.DEATHLESS),
            hasBarrier = true,
            hasDeathless = true
        )
        val enemyHitter = UnitOnBoard(
            instanceId = "e_hit",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 2,
            health = 5,
            maxHealth = 5,
            keywords = emptySet()
        )
        var state = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_lux",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            round = 1,
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 20,
            enemyMaxHp = 20,
            playerBoard = listOf(innateBarrierUnit),
            enemyBoard = listOf(enemyHitter),
            attackingUnitIds = listOf("p_bar"),
            blockPairings = mapOf("p_bar" to "e_hit")
        )

        state = CombatEngine.resolveCombatResolution(state, playerIsAttacking = true, logs = mutableListOf())
        val afterHit = state.playerBoard.single { it.instanceId == "p_bar" }
        assertFalse(afterHit.hasBarrier)
        assertTrue(afterHit.keywords.contains(Keyword.BARRIER))

        // Next round clears temporary hasBarrier without stripping innate Keyword.BARRIER
        state = CombatEngine.advanceToNextRound(state.copy(playerBoard = listOf(afterHit.copy(hasBarrier = true))), mutableListOf())
        val nextRoundUnit = state.playerBoard.single { it.instanceId == "p_bar" }
        assertFalse(nextRoundUnit.hasBarrier)
        assertTrue(nextRoundUnit.keywords.contains(Keyword.BARRIER))

        // Deathless revival restores hasBarrier for units with innate Keyword.BARRIER
        val lethalShot = CardCatalog.getCard("card_mystic_shot").copy(effectValue = 5)
        val afterDeathless = CombatEngine.resolveSingleSpellEffect(
            state.copy(playerBoard = listOf(nextRoundUnit)),
            lethalShot,
            sourceIsPlayer = false,
            logs = mutableListOf()
        )
        val revived = afterDeathless.playerBoard.single()
        assertFalse(revived.instanceId == "p_bar")
        assertEquals(1, revived.health)
        assertTrue(revived.hasBarrier)
    }

    @Test
    fun `enemy lifesteal heals enemy nexus and ashe frostbite aura does not buff frostbitten allies`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        val enemyLifesteal = UnitOnBoard(
            instanceId = "e_ls",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 4,
            health = 4,
            maxHealth = 4,
            keywords = setOf(Keyword.LIFESTEAL)
        )
        val enemyFrozen = UnitOnBoard(
            instanceId = "e_frz",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 2,
            health = 3,
            maxHealth = 3,
            keywords = emptySet(),
            isFrostbitten = true
        )
        val playerFrostbittenAtk = UnitOnBoard(
            instanceId = "p_frz",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = true,
            power = 3,
            health = 3,
            maxHealth = 3,
            keywords = emptySet(),
            isFrostbitten = true
        )
        val playerHealthyAtk = UnitOnBoard(
            instanceId = "p_ok",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = true,
            power = 2,
            health = 3,
            maxHealth = 3,
            keywords = emptySet()
        )

        // 1. Enemy Lifesteal unblocked strike heals Enemy Nexus (10 -> 14), not Player Nexus (20 -> 16)
        val enemyAtkState = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_ashe",
            starLevel = 2,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 20,
            playerMaxHp = 30,
            enemyNexusHp = 10,
            enemyMaxHp = 20,
            enemyBoard = listOf(enemyLifesteal, enemyFrozen),
            playerBoard = listOf(playerFrostbittenAtk, playerHealthyAtk),
            attackingUnitIds = listOf("e_ls"),
            blockPairings = emptyMap(),
            playerInitiatedCombat = false
        )
        val afterEnemyAtk = CombatEngine.resolveCombatResolution(enemyAtkState, playerIsAttacking = false, logs = mutableListOf())
        assertEquals(16, afterEnemyAtk.playerNexusHp)
        assertEquals(14, afterEnemyAtk.enemyNexusHp)

        // 2. Ashe 2★ Frostbite aura (+1 per Frostbitten enemy):
        //    - p_frz is Frostbitten -> stays 0 strike power, deals 0 to enemy Nexus
        //    - p_ok is NOT Frostbitten -> gets +1 aura -> deals 3 to enemy Nexus (14 -> 11)
        val playerAtkState = afterEnemyAtk.copy(
            attackingUnitIds = listOf("p_frz", "p_ok"),
            blockPairings = emptyMap(),
            playerInitiatedCombat = true
        )
        val afterPlayerAtk = CombatEngine.resolveCombatResolution(playerAtkState, playerIsAttacking = true, logs = mutableListOf())
        assertEquals(11, afterPlayerAtk.enemyNexusHp)
    }

    @Test
    fun `strict id lookups log missing ids and findOrNull returns null`() {
        assertNull(CardCatalog.findCardOrNull("missing_card_id"))
        assertNull(CardCatalog.findItemOrNull("missing_item_id"))
        assertNull(CardCatalog.findPowerOrNull("missing_power_id"))
        assertNull(CardCatalog.findRelicOrNull("missing_relic_id"))
        assertNull(CardCatalog.findChampionOrNull("missing_champion_id"))
        assertNull(AdventureCatalog.findAdventureOrNull("missing_adventure_id"))

        val recordedCardErrors = mutableListOf<Pair<String, String>>()
        val recordedAdvErrors = mutableListOf<String>()
        CardCatalog.missingIdObserver = { kind, id -> recordedCardErrors.add(kind to id) }
        AdventureCatalog.missingIdObserver = { id -> recordedAdvErrors.add(id) }
        try {
            CardCatalog.getCard("missing_card_id")
            CardCatalog.getItem("missing_item_id")
            CardCatalog.getPower("missing_power_id")
            CardCatalog.getRelic("missing_relic_id")
            CardCatalog.getChampion("missing_champion_id")
            AdventureCatalog.getAdventure("missing_adventure_id")
        } finally {
            CardCatalog.missingIdObserver = null
            AdventureCatalog.missingIdObserver = null
        }

        assertEquals(
            listOf(
                "card" to "missing_card_id",
                "item" to "missing_item_id",
                "power" to "missing_power_id",
                "relic" to "missing_relic_id",
                "champion" to "missing_champion_id"
            ),
            recordedCardErrors
        )
        assertEquals(listOf("missing_adventure_id"), recordedAdvErrors)
    }

    @Test
    fun `celestial might and nightmare curse mutators apply in combat encounters`() {
        val targonAdv = AdventureCatalog.getAdventure("adv_targon_nightmare")
        val champ = CardCatalog.getChampion("champ_anivia")
        val loadout = ChampionLoadout(championId = champ.id, isUnlocked = true, starLevel = 1)
        val runState = RunState(
            runId = "run_mut_test",
            adventureId = targonAdv.id,
            championId = champ.id,
            currentNodeId = "d_fight_1a",
            completedNodeIds = emptyList(),
            currentNexusHp = 30,
            maxNexusHp = 30,
            gold = 0,
            rerollsRemaining = 2,
            revivesRemaining = 1,
            activePowerIds = emptyList(),
            runDeck = champ.baseDeck
        )

        // Regular node with enemyStartingMana = 1 gets bumped to 4 by mut_celestial_might
        // and does NOT get card_curse_suppression because node.type != FINAL_BOSS
        val lowManaRegularNode = AdventureCatalog.getAdventure("adv_demacia_outskirts")
            .mapNodes.first { it.id == "d_fight_1a" }
        val regularCombat = CombatEngine.createEncounter(runState, loadout, targonAdv, lowManaRegularNode)
        assertEquals(4, regularCombat.enemyMana)
        assertEquals(4, regularCombat.enemyMaxMana)
        assertTrue(regularCombat.playerHand.none { it.template.id == "card_curse_suppression" })

        // Final Boss node with mut_nightmare_curse afflicts opening hand with card_curse_suppression
        val bossNode = targonAdv.mapNodes.first { it.type == NodeType.FINAL_BOSS }
        val bossCombat = CombatEngine.createEncounter(runState, loadout, targonAdv, bossNode)
        assertEquals(4, bossCombat.enemyMana)
        assertTrue(bossCombat.playerHand.any { it.template.id == "card_curse_suppression" })
    }

    @Test
    fun `drawing from empty deck deals fatigue damage and can end game`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        val playerEmptyState = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_anivia",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 4,
            playerMaxHp = 30,
            enemyNexusHp = 20,
            enemyMaxHp = 20,
            playerDrawPile = emptyList()
        )

        val afterFirstPlayerFatigue = CombatEngine.drawPlayerCard(playerEmptyState)
        assertEquals(4 - CombatEngine.EMPTY_DECK_FATIGUE_DAMAGE, afterFirstPlayerFatigue.playerNexusHp)
        assertNull(afterFirstPlayerFatigue.playerWon)
        assertTrue(afterFirstPlayerFatigue.combatLog.any { it.contains("hết", ignoreCase = true) })

        val afterLethalPlayerFatigue = CombatEngine.drawPlayerCard(afterFirstPlayerFatigue)
        assertEquals(0, afterLethalPlayerFatigue.playerNexusHp)
        assertEquals(CombatPhase.GAME_OVER, afterLethalPlayerFatigue.phase)
        assertEquals(false, afterLethalPlayerFatigue.playerWon)

        val enemyEmptyState = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_anivia",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 20,
            playerMaxHp = 30,
            enemyNexusHp = CombatEngine.EMPTY_DECK_FATIGUE_DAMAGE,
            enemyMaxHp = 20,
            enemyDrawPool = emptyList()
        )
        val afterLethalEnemyFatigue = CombatEngine.drawEnemyCard(enemyEmptyState)
        assertEquals(0, afterLethalEnemyFatigue.enemyNexusHp)
        assertEquals(CombatPhase.GAME_OVER, afterLethalEnemyFatigue.phase)
        assertEquals(true, afterLethalEnemyFatigue.playerWon)
    }

    @Test
    fun `player and ai share fast spell response windows during attack and block phases`() {
        val adv = AdventureCatalog.getAdventure("adv_demacia_outskirts")
        val node = adv.mapNodes.first { it.id == "d_fight_1a" }

        val playerUnit = UnitOnBoard(
            instanceId = "p_unit",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = true,
            power = 3,
            health = 3,
            maxHealth = 3,
            keywords = emptySet()
        )
        val enemyUnit = UnitOnBoard(
            instanceId = "e_unit",
            template = CardCatalog.getCard("card_cithria"),
            ownerIsPlayer = false,
            power = 3,
            health = 2,
            maxHealth = 2,
            keywords = emptySet()
        )
        val playerFastShot = HandCardInstance(
            instanceId = "hc_mystic",
            template = CardCatalog.getCard("card_mystic_shot"),
            effectiveCost = 2
        )
        val playerSlowSpell = HandCardInstance(
            instanceId = "hc_slow",
            template = CardCatalog.getCard("card_golden_aegis"),
            effectiveCost = 4
        )

        // 1. Attack declaration spell-response window (COMBAT_DECLARE_ATTACK_PHASE)
        var atkWindowState = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_anivia",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 20,
            enemyMaxHp = 20,
            playerMana = 5,
            playerMaxMana = 5,
            enemyMana = 5,
            enemyMaxMana = 5,
            playerBoard = listOf(playerUnit),
            enemyBoard = listOf(enemyUnit),
            playerHand = listOf(playerFastShot, playerSlowSpell),
            enemyHand = listOf(CardCatalog.getCard("card_steel_tempest")),
            attackingUnitIds = listOf("p_unit"),
            phase = CombatPhase.COMBAT_DECLARE_ATTACK_PHASE,
            priorityHolder = PriorityHolder.PLAYER
        )

        assertTrue(atkWindowState.canPlayCard(playerFastShot))
        assertFalse(atkWindowState.canPlayCard(playerSlowSpell))

        atkWindowState = CombatEngine.playCardFromHand(atkWindowState, "hc_mystic")
        assertEquals(CombatPhase.COMBAT_DECLARE_ATTACK_PHASE, atkWindowState.phase)
        assertEquals(PriorityHolder.ENEMY, atkWindowState.priorityHolder)
        assertEquals(1, atkWindowState.spellStack.size)

        // AI responds with reactive Fast spell (Steel Tempest) and returns priority to player
        atkWindowState = EnemyAIController.executeTurn(atkWindowState)
        assertEquals(CombatPhase.COMBAT_DECLARE_ATTACK_PHASE, atkWindowState.phase)
        assertEquals(PriorityHolder.PLAYER, atkWindowState.priorityHolder)
        assertEquals(2, atkWindowState.spellStack.size)

        // Player passes to resolve stack LIFO; priority returns to player in COMBAT_DECLARE_ATTACK_PHASE
        atkWindowState = CombatEngine.passPriority(atkWindowState)
        assertEquals(CombatPhase.COMBAT_DECLARE_ATTACK_PHASE, atkWindowState.phase)
        assertEquals(PriorityHolder.PLAYER, atkWindowState.priorityHolder)
        assertTrue(atkWindowState.spellStack.isEmpty())
        assertTrue(atkWindowState.playerBoard.single().isStunned)
        assertTrue(atkWindowState.enemyBoard.isEmpty())

        // 2. Block declaration spell-response window (COMBAT_DECLARE_BLOCK_PHASE)
        var blkWindowState = CombatState(
            encounterNode = node,
            adventure = adv,
            championId = "champ_anivia",
            starLevel = 1,
            equippedRelics = emptyList(),
            activePowers = emptyList(),
            mutators = emptyList(),
            playerNexusHp = 30,
            playerMaxHp = 30,
            enemyNexusHp = 20,
            enemyMaxHp = 20,
            playerMana = 5,
            playerMaxMana = 5,
            enemyMana = 5,
            enemyMaxMana = 5,
            playerBoard = listOf(playerUnit),
            enemyBoard = listOf(enemyUnit),
            playerHand = listOf(playerFastShot, playerSlowSpell),
            enemyHand = listOf(CardCatalog.getCard("card_steel_tempest")),
            attackingUnitIds = listOf("e_unit"),
            playerInitiatedCombat = false,
            phase = CombatPhase.COMBAT_DECLARE_BLOCK_PHASE,
            priorityHolder = PriorityHolder.PLAYER
        )

        assertTrue(blkWindowState.canPlayCard(playerFastShot))
        assertFalse(blkWindowState.canPlayCard(playerSlowSpell))

        blkWindowState = CombatEngine.playCardFromHand(blkWindowState, "hc_mystic")
        assertEquals(CombatPhase.COMBAT_DECLARE_BLOCK_PHASE, blkWindowState.phase)
        assertEquals(PriorityHolder.ENEMY, blkWindowState.priorityHolder)
        assertEquals(1, blkWindowState.spellStack.size)

        // AI responds with reactive Fast spell and passes priority back to defending player
        blkWindowState = EnemyAIController.executeTurn(blkWindowState)
        assertEquals(CombatPhase.COMBAT_DECLARE_BLOCK_PHASE, blkWindowState.phase)
        assertEquals(PriorityHolder.PLAYER, blkWindowState.priorityHolder)
        assertEquals(2, blkWindowState.spellStack.size)

        // Defending player commits block -> resolves spell stack first, then combat resolution
        blkWindowState = CombatEngine.passPriority(blkWindowState)
        assertEquals(CombatPhase.MAIN_ACTION_PHASE, blkWindowState.phase)
        assertEquals(PriorityHolder.PLAYER, blkWindowState.priorityHolder)
        assertTrue(blkWindowState.spellStack.isEmpty())
        // Mystic Shot (2 dmg) killed e_unit (2 hp) before combat resolution hit Player Nexus
        assertEquals(30, blkWindowState.playerNexusHp)
    }

    @Test
    fun `shadowIsles5Star_fioraAndViego_deckLimitsDeadlyAndNewMechanicsWork`() {
        val adv = AdventureCatalog.getAdventure("adv_shadow_isles_5star")
        assertEquals(14, adv.mapNodes.size)

        // 1. Viego (B197): 7 lá x 3 bản = 21 lá, không có Màn Sương Xâm Chiếm trong bộ bài rút
        val viegoNode = adv.mapNodes.last()
        assertEquals("s5_viego", viegoNode.id)
        assertEquals(60, viegoNode.enemyMaxHp)
        assertEquals(5, viegoNode.enemyStartingMana)
        assertFalse(viegoNode.enemyDeckCardIds.contains("card_encroaching_mist"))

        val dummyRun = RunState(
            runId = "test_run",
            championId = "champ_garen",
            adventureId = adv.id,
            currentNodeId = "s5_start",
            currentNexusHp = 30,
            maxNexusHp = 30,
            gold = 100,
            rerollsRemaining = 2,
            runDeck = listOf(DeckCardEntry("card_garen", 2), DeckCardEntry("card_cithria", 6))
        )
        val viegoCombat = CombatEngine.startCombat(dummyRun, viegoNode)
        // Viego được triệu hồi lúc Game Start: 6|6 + Chí Tử (+50% làm tròn lên) = 9|9
        val boardViego = viegoCombat.enemyBoard.first { it.template.id == "card_viego" }
        assertEquals(9, boardViego.power)
        assertEquals(9, boardViego.health)
        // 21 lá tổng - 4 lá trên tay khởi đầu = 17 lá còn lại trong bộ bài rút
        assertEquals(17, viegoCombat.enemyDrawPile.size)

        // 2. Fiora (B278): triệu hồi lúc Game Start (6|6 -> Chí Tử 9|9)
        val fioraNode = adv.mapNodes.first { it.id == "s5_fiora" }
        val fioraCombat = CombatEngine.startCombat(dummyRun, fioraNode)
        val boardFiora = fioraCombat.enemyBoard.first { it.template.id == "card_fiora" }
        assertEquals(9, boardFiora.power)
        assertEquals(9, boardFiora.health)
    }

    @Test
    fun `shadowIsles5Star_healerNodesAndChampionItemChest_workInViewModel`() = runTest(testDispatcher) {
        val repo = GameRepository(FakeGameDao(), testDispatcher)
        repo.ensureSeeded()
        val vm = GameViewModel(repo)
        advanceUntilIdle()

        vm.startAdventure("adv_shadow_isles_5star")
        advanceUntilIdle()

        val initialRun = vm.uiState.value.activeRun!!
        val maxHp = initialRun.maxNexusHp

        // 1. s5_heal_1: +10 fixed HP
        vm.selectMapNode("s5_b204")
        val afterB204 = initialRun.copy(
            currentNodeId = "s5_b118",
            completedNodeIds = initialRun.completedNodeIds + listOf("s5_b204", "s5_b118"),
            currentNexusHp = 20
        )
        // Simulate progression right before s5_heal_1
        vm.abandonSavedRun()
        advanceUntilIdle()

        // Test all 3 Shadow Isles healer nodes and champion item chest via ViewModel state progression
        vm.startAdventure("adv_shadow_isles_5star")
        advanceUntilIdle()
        val adv = AdventureCatalog.getAdventure("adv_shadow_isles_5star")
        assertTrue(adv.mapNodes.first { it.id == "s5_heal_1" }.healAmount == 10)
        assertTrue(adv.mapNodes.first { it.id == "s5_heal_2" }.isFullHeal)
        assertTrue(adv.mapNodes.first { it.id == "s5_heal_3" }.healAmount == 15)
        assertTrue(adv.mapNodes.first { it.id == "s5_champ_item" }.isChampionItemNode)

        // Check s5_heal_1 (+10)
        vm.applyRunAndSelectForTest(
            afterB204.copy(currentNexusHp = 18, maxNexusHp = maxHp),
            "s5_heal_1"
        )
        assertEquals(AppScreen.Healer, vm.uiState.value.screen)
        vm.healAtHealer()
        advanceUntilIdle()
        assertEquals(minOf(maxHp, 28), vm.uiState.value.activeRun!!.currentNexusHp)
        assertEquals(AppScreen.AdventureMap, vm.uiState.value.screen)

        // Check s5_heal_2 (100% full heal)
        val beforeHeal2 = vm.uiState.value.activeRun!!.copy(
            currentNodeId = "s5_fiora",
            completedNodeIds = vm.uiState.value.activeRun!!.completedNodeIds + listOf("s5_b277", "s5_fiora"),
            currentNexusHp = 7
        )
        vm.applyRunAndSelectForTest(beforeHeal2, "s5_heal_2")
        assertEquals(AppScreen.Healer, vm.uiState.value.screen)
        vm.healAtHealer()
        advanceUntilIdle()
        assertEquals(maxHp, vm.uiState.value.activeRun!!.currentNexusHp)

        // Check s5_champ_item (3 champion items -> attaches directly to champion card)
        val beforeChampChest = vm.uiState.value.activeRun!!.copy(
            currentNodeId = "s5_b184",
            completedNodeIds = vm.uiState.value.activeRun!!.completedNodeIds + "s5_b184"
        )
        vm.applyRunAndSelectForTest(beforeChampChest, "s5_champ_item")
        assertEquals(AppScreen.ItemChest, vm.uiState.value.screen)
        assertEquals(
            listOf("item_titan_crest", "item_warmog_blessing", "item_mana_vitality"),
            vm.uiState.value.chestChampionItemOptions.map { it.id }
        )
        vm.applyChampionChestItem("item_mana_vitality")
        advanceUntilIdle()
        val afterChampChestRun = vm.uiState.value.activeRun!!
        assertEquals(AppScreen.AdventureMap, vm.uiState.value.screen)
        assertTrue(afterChampChestRun.completedNodeIds.contains("s5_champ_item"))
        val aniviaEntry = afterChampChestRun.runDeck.first { it.cardId == "card_anivia" }
        assertTrue(aniviaEntry.attachedItemIds.contains("item_mana_vitality"))
        assertTrue(vm.uiState.value.chestChampionItemOptions.isEmpty())

        // Check s5_heal_3 (+15)
        val beforeHeal3 = afterChampChestRun.copy(
            currentNodeId = "s5_b178",
            completedNodeIds = afterChampChestRun.completedNodeIds + listOf("s5_shop_2", "s5_b178"),
            currentNexusHp = 12
        )
        vm.applyRunAndSelectForTest(beforeHeal3, "s5_heal_3")
        vm.healAtHealer()
        advanceUntilIdle()
        assertEquals(minOf(maxHp, 27), vm.uiState.value.activeRun!!.currentNexusHp)
    }

    private fun GameViewModel.applyRunAndSelectForTest(run: RunState, nodeId: String) {
        _uiState.value = _uiState.value.copy(activeRun = run, screen = AppScreen.AdventureMap)
        selectMapNode(nodeId)
    }
}
