package com.nezyops.echo.core
data class ChatMessage(val id:String,val role:String,val text:String,val timestampMs:Long=System.currentTimeMillis())
interface ConversationStore{fun messages():List<ChatMessage>;fun clear()}
class InMemoryConversationStore:ConversationStore{private val list=mutableListOf<ChatMessage>();override fun messages()=list.toList();override fun clear(){list.clear()}}
