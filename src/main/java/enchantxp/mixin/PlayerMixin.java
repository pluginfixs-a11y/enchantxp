package enchantxp.mixin;

import enchantxp.EnchantXp;
import enchantxp.EnchantXpPlayerAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ваниль (26.2, байткод {@code Player.onEnchantmentPerformed}):
 * <pre>
 *   this.experienceLevel -= levels;            // 1/2/3 уровня, независимо от текущего уровня
 *   if (this.experienceLevel &lt; 0) { level = 0; progress = 0; total = 0; }
 *   this.enchantmentSeed = this.random.nextInt();
 * </pre>
 * Заменяем списание на фиксированное число очков опыта: запоминаем totalExperience на входе,
 * после ванили пересобираем состояние из {@code before - цена}. Штатный
 * {@code giveExperiencePoints} корректно пересчитывает уровень и прогресс из общего опыта,
 * поэтому «долг» из-за ванильного вычитания уровней без totalExperience не остаётся.
 * Цена зависит от полок у стола: их число кладёт {@code EnchantmentMenuMixin} перед вызовом.
 */
@Mixin(Player.class)
public abstract class PlayerMixin implements EnchantXpPlayerAccess {
	@Unique
	private int enchantxp$xpBefore;

	/** Score в таб-листе до пересчёта: giveExperiencePoints начисляет его за каждый очко опыта. */
	@Unique
	private int enchantxp$scoreBefore;

	/** Действующих полок у стола на момент клика; 0 — стол без полок или вызов мимо стола. */
	@Unique
	private int enchantxp$bookshelves;

	/** Исходная метка последнего повышения уровня до пересборки опыта. */
	@Unique
	private int enchantxp$lastLevelUpTimeBefore;

	/** Метка последнего «нового уровня» — ваниль играет звук, когда она старше 100 тиков. */
	@Shadow
	private int lastLevelUpTime;

	@Override
	public void enchantxp$setBookshelves(int bookshelves) {
		this.enchantxp$bookshelves = bookshelves;
	}

	@Inject(method = "onEnchantmentPerformed", at = @At("HEAD"))
	private void enchantxp$captureXp(ItemStack stack, int levels, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		// /xp set N levels меняет только level/progress и не трогает totalExperience:
		// считаем доступный опыт из триады, иначе после такой команды зачарование обнулит уровни.
		this.enchantxp$xpBefore = EnchantXp.availableXp(self);
		this.enchantxp$scoreBefore = self.getScore();
		this.enchantxp$lastLevelUpTimeBefore = this.lastLevelUpTime;
	}

	@Inject(method = "onEnchantmentPerformed", at = @At("TAIL"))
	private void enchantxp$chargeFixedXp(ItemStack stack, int levels, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		int price = EnchantXp.config().priceFor(levels, this.enchantxp$bookshelves);
		int target = Math.max(0, this.enchantxp$xpBefore - price);

		// giveExperiencePoints набирает уровень по одному и на каждом кратном пяти играет
		// звук нового уровня. На время пересборки сдвигаем метку вперёд, а после — возвращаем
		// исходную, чтобы не глушить подлинный ванильный звук на 100 тиков после зачарования.
		this.lastLevelUpTime = self.tickCount;

		self.totalExperience = 0;
		self.experienceLevel = 0;
		self.experienceProgress = 0.0F;
		self.giveExperiencePoints(target);
		this.lastLevelUpTime = this.enchantxp$lastLevelUpTimeBefore;

		// giveExperiencePoints льёт score за полученный опыт, а ванильное зачарование score
		// не трогает: без этого каждое зачарование накручивало бы таб-лист на сотни очков.
		self.setScore(this.enchantxp$scoreBefore);

		// число полок нужно только за этот вызов; дальше цена любого внешнего вызова — слабая.
		this.enchantxp$bookshelves = 0;
	}
}
