package com.ccu.addition.command;

/** 区分命令尚未就绪、已经存在和本次才挂载的情况。 */
public enum Attachment {
	MISSING, PRESENT, ADDED
}
