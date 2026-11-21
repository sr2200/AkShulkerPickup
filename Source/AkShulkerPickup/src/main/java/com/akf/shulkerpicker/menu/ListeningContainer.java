package com.akf.shulkerpicker.menu;

import net.minecraft.world.SimpleContainer;

/** 中身が変わるたびに通知するコンテナ。26.3 の SimpleContainer には addListener が無いので setChanged を上書きする。 */
public class ListeningContainer extends SimpleContainer {
	private Runnable listener;

	public ListeningContainer(int size) {
		super(size);
	}

	/** 中身を入れ終えてから設定する（初期化中の setItem では通知しない）。 */
	public void setListener(Runnable listener) {
		this.listener = listener;
	}

	@Override
	public void setChanged() {
		super.setChanged();
		if (listener != null) {
			listener.run();
		}
	}
}
