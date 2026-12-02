package com.sevensoupcans.sfsoftware.util.ui;

public interface GUIElement 
{
	void draw();
	int getHeight();
	int getWidth();
	int getX();
	int getY();
	
	default void setHeight(int height)
	{
	}
	
	default void setWidth(int width)
	{
	}
	
	default void setX(int X) 
	{
	}
	
	default void setY(int Y) 
	{
	}
	
	default boolean shouldRemove()
	{
		return false;
	}
	
	void update();
}
